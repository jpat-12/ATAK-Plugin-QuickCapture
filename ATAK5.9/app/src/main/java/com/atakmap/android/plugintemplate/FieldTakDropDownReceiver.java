package com.atakmap.android.plugintemplate;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.atakmap.android.cot.CotMapComponent;
import com.atakmap.android.dropdown.DropDown.OnStateListener;
import com.atakmap.android.ipc.AtakBroadcast;
import com.atakmap.android.dropdown.DropDownReceiver;
import com.atakmap.android.icons.IconsMapAdapter;
import com.atakmap.android.maps.MapEvent;
import com.atakmap.android.maps.MapEventDispatcher;
import com.atakmap.android.maps.MapItem;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.maps.Marker;
import com.atakmap.android.plugintemplate.qc.ArcGisQuickCaptureClient;
import com.atakmap.android.plugintemplate.qc.PhotoRule;
import com.atakmap.android.plugintemplate.qc.QuickCaptureProject;
import com.atakmap.android.plugintemplate.ui.CapturePanel;
import com.atakmap.android.plugintemplate.ui.PlateColor;
import com.atakmap.android.plugintemplate.ui.ReportForm;
import com.atakmap.android.plugintemplate.ui.ReportLog;
import com.atakmap.coremap.cot.event.CotDetail;
import com.atakmap.coremap.cot.event.CotEvent;
import com.atakmap.coremap.cot.event.CotPoint;
import com.atakmap.coremap.maps.assets.Icon;
import com.atakmap.coremap.maps.coords.GeoPoint;
import com.atakmap.coremap.maps.coords.GeoPointMetaData;
import com.atakmap.coremap.maps.time.CoordinatedTime;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class FieldTakDropDownReceiver extends DropDownReceiver
        implements OnStateListener, CapturePanel.Listener {
    public static final String SHOW = "com.atakmap.android.quickcapture.SHOW_PLUGIN";

    private final Context pluginContext;
    private final ArcGisQuickCaptureClient client = new ArcGisQuickCaptureClient();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    /** Pref holding hosts outside ArcGIS Online that the user allowed to receive the token. */
    private static final String PREF_TOKEN_HOSTS = "token_hosts";
    /** Hosts the user declined this session, so a sync loop doesn't ask again for each layer. */
    private final Set<String> tokenDeclinedHosts = ConcurrentHashMap.newKeySet();
    private final ExecutorService iconWorker = Executors.newSingleThreadExecutor();
    private final CapturePanel panel;
    /** The ArcGIS token of the open project ("" for none). Read by the worker threads. */
    private volatile String token = "";
    /** What was last asked to open, for "Try again" and for the link page. */
    private String triedSource = "";
    private String triedToken = "";
    private QuickCaptureProject project;
    private final Map<String, Object> projectInputValues = new LinkedHashMap<>();
    private final Map<String, Marker> layerMarkers = new LinkedHashMap<>();
    /** Our own markers whose report got no id back: CoT UID → layer. Gone once the layer is read. */
    private final Map<String, String> tempMarkerLayers = new LinkedHashMap<>();
    /** CoT UID → ArcGIS OBJECTID, for syncing edits back to the feature layer */
    private final Map<String, Long> markerObjectIds = new LinkedHashMap<>();
    /** CoT UID → feature layer URL, so we know which layer to update */
    private final Map<String, String> markerLayerUrls = new LinkedHashMap<>();
    private MapEventDispatcher.MapEventDispatchListener dragSyncListener;
    private final Map<String, String> templateIconUris = new LinkedHashMap<>();
    private String projectIconsetUid = null;
    private final Map<String, byte[]> iconsetPngBytes = new LinkedHashMap<>();  // filename → PNG
    private final Map<String, String> templateFilenames = new LinkedHashMap<>(); // templateId → filename
    /** The open project's icons as an ATAK iconset, once they are downloaded. */
    private byte[] iconsetZip;
    private final ReportLog<Report> log = new ReportLog<>();
    private boolean projectQuestionsAnswered;
    private boolean spotOnMap;
    private ReportForm form;
    private PhotoCamera camera;
    private View banner;
    private MapEventDispatcher.MapEventDispatchListener placementListener;
    private final Runnable refreshPlates = this::refreshPlates;

    /** One report, kept whole so that it can be sent again exactly as it was. */
    private static final class Report {
        final QuickCaptureProject project;
        final QuickCaptureProject.Template template;
        final GeoPoint point;
        final JSONObject attributes;
        final String layerUrl;
        final List<File> photos;
        /** Set once ArcGIS has the report, so a retry sends only the photos. */
        boolean arrived;
        /** The server took the connection but never answered: it may have saved the report. */
        boolean mayHaveArrived;
        long objectId = -1;

        Report(QuickCaptureProject project, QuickCaptureProject.Template template, GeoPoint point,
               JSONObject attributes, String layerUrl, List<File> photos) {
            this.project = project;
            this.template = template;
            this.point = point;
            this.attributes = attributes;
            this.layerUrl = layerUrl;
            this.photos = new ArrayList<>(photos);
        }
    }

    public FieldTakDropDownReceiver(MapView mapView, Context pluginContext) {
        super(mapView);
        this.pluginContext = pluginContext;
        panel = new CapturePanel(pluginContext, this);
        setRetain(true);
        client.setTokenApprover(this::approveTokenHost);
        restore();
        dragSyncListener = event -> {
            MapItem item = event.getItem();
            if (item == null) return;
            String uid = item.getUID();
            Long objectId = markerObjectIds.get(uid);
            String layerUrl = markerLayerUrls.get(uid);
            if (objectId == null || layerUrl == null || !(item instanceof Marker)) return;
            GeoPoint pt = ((Marker) item).getPoint();
            worker.execute(() -> {
                try {
                    client.updateFeature(layerUrl, token, objectId, pt, new JSONObject());
                } catch (Exception ignored) {}
            });
        };
        getMapView().getMapEventDispatcher().addMapEventListener(
                MapEvent.ITEM_DRAG_DROPPED, dragSyncListener);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (SHOW.equals(intent.getAction())) {
            openPane();
        }
    }

    private void openPane() {
        showDropDown(panel, HALF_WIDTH, FULL_HEIGHT, FULL_WIDTH, HALF_HEIGHT, false, this);
        if (camera != null) camera.collect();
    }

    // ── Opening a project ─────────────────────────────────────────────────────

    /** The page that fits what is open right now. */
    private void showCurrent() {
        if (project == null) {
            panel.showFirst(false);
        } else if (!projectQuestionsAnswered) {
            final QuickCaptureProject asked = project;
            panel.showProjectQuestions(asked, new ReportForm.Listener() {
                @Override public void onBack() {}
                @Override public void onTakePhoto() {}
                @Override public void onSend(Map<String, Object> answers) {
                    if (project != asked) return;
                    projectInputValues.clear();
                    projectInputValues.putAll(answers);
                    projectQuestionsAnswered = true;
                    showCurrent();
                }
            });
        } else {
            panel.showHome(project);
            panel.setSpotMode(spotOnMap);
            refreshPlates();
        }
    }

    @Override public void onScan() {
        new QrScanDialog(getMapView().getContext(), pluginContext, value -> load(value, token)).show();
    }

    @Override public void onPasteLink() {
        panel.showLink(project == null ? triedSource : "", project == null ? triedToken : token);
    }

    @Override public void onOpenLink(String link, String typedToken) {
        load(link, typedToken);
    }

    @Override public void onTryAgain() {
        load(triedSource, triedToken);
    }

    @Override public void onOpenAnother() {
        panel.showFirst(project != null);
    }

    private void load(String raw, String withToken) {
        if (raw == null || raw.trim().isEmpty()) {
            toast("Paste the project's link first");
            return;
        }
        if (log.failedCount() > 0) {
            confirm("Open another project?", unsentWarning(), "Open and delete them", () -> {
                deleteReports(log.takeAllFailed());
                load(raw, withToken);
            });
            return;
        }
        final String source = raw.trim();
        final String tokenToUse = withToken == null ? "" : withToken.trim();
        triedSource = source;
        triedToken = tokenToUse;
        // With a project open, its link stays saved until the new one has really opened.
        if (project == null) saveSource(source, tokenToUse);
        panel.showOpening();
        worker.execute(() -> {
            try {
                QuickCaptureProject loaded = client.downloadProject(source, tokenToUse);
                getMapView().post(() -> showProject(loaded, tokenToUse));
            } catch (Exception e) {
                getMapView().post(() -> openFailed(source, tokenToUse, e));
            }
        });
    }

    private void openFailed(String source, String usedToken, Exception e) {
        if (!source.equals(triedSource) || panel.page() != CapturePanel.Page.OPENING) return;
        String message = String.valueOf(e.getMessage());
        // ArcGIS's answers for a missing, expired or too weak token.
        if (message.startsWith("ArcGIS error 403") || message.startsWith("ArcGIS error 498")
                || message.startsWith("ArcGIS error 499")) {
            panel.showLink(source, usedToken);
            toast(usedToken.isEmpty() ? "This project is private. Enter its access token."
                    : "ArcGIS refused the access token. It may have expired.");
        } else {
            panel.showOpenFailed(e instanceof IOException
                    ? "Check the connection, then try again." : message);
        }
    }

    private void saveSource(String source, String tokenToSave) {
        preferences().edit().putString("source", source).putString("token", tokenToSave).apply();
    }

    private void showProject(QuickCaptureProject loaded, String usedToken) {
        // The user removed the project or asked for another one while this one was loading.
        if (!usedToken.equals(triedToken) || !String.valueOf(loaded.source).equals(triedSource)) return;
        project = loaded;
        token = usedToken;
        saveSource(loaded.source, usedToken);
        projectIconsetUid = extractIconsetUid(loaded.source, loaded.itemId);
        iconsetZip = null;
        iconsetPngBytes.clear();
        templateFilenames.clear();
        templateIconUris.clear();
        log.clear();
        panel.clearHome();
        projectInputValues.clear();
        projectQuestionsAnswered = loaded.projectInputs().isEmpty();
        showCurrent();
        loadAllIcons();
    }

    // ── Pages and the back arrow ──────────────────────────────────────────────

    @Override public void onGear() {
        if (project != null) panel.showProject(project.title);
    }

    @Override public void onBack() {
        switch (panel.page()) {
            case LINK:
                panel.showFirst(project != null);
                break;
            case FIRST:
                onGear();
                break;
            default:
                leaveReport();
        }
    }

    /** Back from a report's page. Asks first when that would lose answers or a photo. */
    private void leaveReport() {
        final ReportForm open = form;
        if (open == null || !open.isStarted()) {
            leaveForm();
            showCurrent();
            return;
        }
        confirm("Leave this report?", "It wasn't sent. Your answers and photos will be deleted.",
                "Leave", () -> {
                    if (form != open) return;
                    leaveForm();
                    showCurrent();
                });
    }

    /** ATAK's back button goes back a page, and closes the pane on a page without an arrow. */
    @Override protected boolean onBackButtonPressed() {
        CapturePanel.Page page = panel.page();
        if (page == CapturePanel.Page.LINK || page == CapturePanel.Page.PROJECT || form != null
                || (page == CapturePanel.Page.FIRST && project != null)) {
            onBack();
            return true;
        }
        return super.onBackButtonPressed();
    }

    private void leaveForm() {
        if (camera != null) camera.discardAll();
        camera = null;
        form = null;
    }

    @Override public void onWindowBack() {
        if (camera != null) camera.collect();
    }

    private void refreshPlates() {
        getMapView().removeCallbacks(refreshPlates);
        if (project == null) return;
        long now = System.currentTimeMillis();
        for (QuickCaptureProject.Template template : project.templates) {
            panel.setPlate(template.id, log.state(template.id), log.text(template.id, now));
        }
        int sent = log.sentCount();
        panel.setNote(sent == 0 ? "" : sent + " sent");
        // "Sent just now" becomes a time after a minute.
        if (sent > 0) getMapView().postDelayed(refreshPlates, 20_000);
    }

    // ── Making a report ───────────────────────────────────────────────────────

    @Override public void onSpotMode(boolean spot) {
        spotOnMap = spot;
        panel.setSpotMode(spot);
    }

    @Override public void onPlate(QuickCaptureProject.Template template) {
        if (project.isReferenceLink(template)) {
            showReferenceLink(template);
        } else if (log.hasFailed(template.id)) {
            retry(template);
        } else if (spotOnMap) {
            startPlacement(template);
        } else {
            reportHere(template);
        }
    }

    /** Press and hold reports a spot on the map, whatever the switch says. */
    @Override public void onPlateHeld(QuickCaptureProject.Template template) {
        if (project.isReferenceLink(template)) return;
        if (log.hasFailed(template.id)) showFailedChoices(template);
        else startPlacement(template);
    }

    private void showFailedChoices(QuickCaptureProject.Template template) {
        String[] choices = {"Try again", "Make a new report", "Delete what wasn't sent"};
        new AlertDialog.Builder(getMapView().getContext())
                .setTitle(template.label)
                .setItems(choices, (dialog, which) -> {
                    if (which == 0) {
                        retry(template);
                    } else if (which == 1) {
                        if (spotOnMap) startPlacement(template); else reportHere(template);
                    } else {
                        deleteReports(log.takeFailed(template.id));
                        refreshPlates();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void reportHere(QuickCaptureProject.Template template) {
        GeoPoint point = getMapView().getSelfMarker() == null
                ? null : getMapView().getSelfMarker().getPoint();
        if (point == null || !point.isValid()) {
            toast("ATAK doesn't know your position yet. Wait for it, or report a spot on the map.");
            return;
        }
        startReport(template, point);
    }

    /**
     * Ask the button's questions and for its photo, if it has any, then send. The position is
     * fixed first, so walking off to frame a photo doesn't move the report.
     */
    private void startReport(QuickCaptureProject.Template template, GeoPoint point) {
        leaveForm();
        final QuickCaptureProject active = project;
        final List<QuickCaptureProject.UserInput> inputs = active.inputsFor(template);
        final String layerUrl;
        try {
            layerUrl = active.urlFor(template);
        } catch (Exception e) {
            toast(e.getMessage());
            return;
        }
        final PhotoRule asked = template.photoRule == null ? PhotoRule.NONE : template.photoRule;
        final Boolean known = client.knownAttachmentSupport(layerUrl);
        final PhotoRule rule = Boolean.FALSE.equals(known) ? PhotoRule.NONE : asked;
        if (inputs.isEmpty() && rule.mode == PhotoRule.Mode.NONE) {
            if (asked.stepFor(false) == PhotoRule.Step.REQUIRED_BUT_LAYER_HAS_NO_ATTACHMENTS) {
                toast(template.label + " asks for a photo, but its layer can't store one. Sending without.");
            }
            send(active, template, layerUrl, Collections.emptyMap(), point, Collections.emptyList());
            return;
        }

        final PhotoCamera photos = new PhotoCamera(getMapView().getContext(), rule, this::showPhotos);
        final ReportForm page = panel.showReport(template, inputs, rule, new ReportForm.Listener() {
            @Override public void onBack() {
                FieldTakDropDownReceiver.this.onBack();
            }
            @Override public void onTakePhoto() {
                photos.takePhoto();
            }
            @Override public void onSend(Map<String, Object> answers) {
                camera = null;   // the report owns the photos now
                form = null;
                send(active, template, layerUrl, answers, point, photos.photos());
            }
        });
        camera = photos;
        form = page;
        if (rule.mode == PhotoRule.Mode.NONE || known != null) return;
        // Not known yet whether the layer can store a photo. No answer (no connection) leaves
        // the page as the project wants it: the photo then waits for the retry with the report.
        worker.execute(() -> {
            final Boolean accepts = client.attachmentSupport(layerUrl, token);
            if (!Boolean.FALSE.equals(accepts)) return;
            getMapView().post(() -> {
                if (form != page) return;
                photos.discardAll();
                if (inputs.isEmpty()) {
                    startReport(template, point);   // now known: sends without a photo
                } else {
                    page.setPhotos(null, 0);
                    page.setPhotoRule(PhotoRule.NONE, "This project's map can't store photos.");
                }
            });
        });
    }

    private void showPhotos() {
        if (form == null || camera == null) return;
        form.setPhotos(camera.lastThumb(dp(76)), camera.photos().size());
    }

    /**
     * Downloads the buttons' icons: a large copy for the button, and a 32 px one for the map
     * and for ATAK's icon library.
     */
    private void loadAllIcons() {
        final QuickCaptureProject proj = project;
        final String uid = projectIconsetUid;
        if (proj == null || uid == null) return;
        final int plateSize = dp(84);
        iconWorker.execute(() -> {
            for (QuickCaptureProject.Template t : proj.templates) {
                if (t.image == null || t.image.isEmpty()) continue;
                if (proj.isReferenceLink(t)) continue;
                Bitmap large = client.downloadTemplateIcon(proj, t, token, plateSize);
                if (large == null) continue;
                // ATAK iconsets expect exactly 32×32.
                Bitmap bm = shrink(large, 32, 32);
                double fit = Math.min(1.0, (double) plateSize
                        / Math.max(large.getWidth(), large.getHeight()));
                Bitmap plate = fit == 1.0 ? large : shrink(large,
                        Math.max(1, (int) Math.round(large.getWidth() * fit)),
                        Math.max(1, (int) Math.round(large.getHeight() * fit)));
                getMapView().post(() -> {
                    if (project == proj) panel.setIcon(t.id, plate);
                });
                String filename = t.image.replaceAll("(?i)\\.svg$", ".png").replace("/", "_");
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                if (!bm.compress(Bitmap.CompressFormat.PNG, 100, baos)) continue;
                iconsetPngBytes.put(filename, baos.toByteArray());
                templateFilenames.put(t.id, filename);
            }
            // Build the iconset ZIP in memory while still on the background thread
            final byte[] zipBytes = buildIconsetZipBytes(uid, proj.title);
            // Write PNGs to disk so setIcon() can use file:// URIs — these work immediately
            // without requiring the iconset to be in ATAK's DB, avoiding the race where
            // ATAK's CoT archive processor overrides setIcon() with a dot.
            File iconDir = new File(
                    android.os.Environment.getExternalStorageDirectory(),
                    "atak/tools/quickcapture/" + uid);
            //noinspection ResultOfMethodCallIgnored
            iconDir.mkdirs();
            Map<String, String> uris = new LinkedHashMap<>();
            for (Map.Entry<String, String> e : templateFilenames.entrySet()) {
                String filename = e.getValue();
                byte[] bytes = iconsetPngBytes.get(filename);
                if (bytes != null) {
                    File f = new File(iconDir, filename);
                    try (FileOutputStream fos = new FileOutputStream(f)) { fos.write(bytes); }
                    catch (Exception ignored) {}
                    uris.put(e.getKey(), "file://" + f.getAbsolutePath());
                }
            }
            getMapView().post(() -> {
                if (project != proj) return;
                templateIconUris.putAll(uris);
                iconsetZip = zipBytes;
            });
        });
    }

    /** Scale down in halves, which keeps thin lines that one big step would lose. */
    private static Bitmap shrink(Bitmap from, int width, int height) {
        Bitmap now = from;
        while (now.getWidth() >= width * 2 && now.getHeight() >= height * 2) {
            now = Bitmap.createScaledBitmap(now, now.getWidth() / 2, now.getHeight() / 2, true);
        }
        return Bitmap.createScaledBitmap(now, width, height, true);
    }

    private byte[] buildIconsetZipBytes(String uid, String projectTitle) {
        if (iconsetPngBytes.isEmpty()) return null;
        try {
            String name = projectTitle != null && !projectTitle.isEmpty() ? projectTitle : "QuickCapture";
            StringBuilder xml = new StringBuilder();
            xml.append("<iconset name=\"").append(xmlEscape(name)).append("\"")
               .append(" uid=\"").append(uid).append("\"")
               .append(" defaultGroup=\"QuickCapture\"")
               .append(" skipResize=\"false\" version=\"1\">\n");
            for (String filename : iconsetPngBytes.keySet()) {
                xml.append("  <icon name=\"").append(xmlEscape(filename)).append("\" />\n");
            }
            xml.append("</iconset>");

            ByteArrayOutputStream zipBuf = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(zipBuf)) {
                zos.putNextEntry(new ZipEntry("iconset.xml"));
                zos.write(xml.toString().getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
                for (Map.Entry<String, byte[]> e : iconsetPngBytes.entrySet()) {
                    zos.putNextEntry(new ZipEntry("QuickCapture/" + e.getKey()));
                    zos.write(e.getValue());
                    zos.closeEntry();
                }
            }
            return zipBuf.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    @Override public void onAddIcons() {
        final byte[] zipBytes = iconsetZip;
        final String uid = projectIconsetUid;
        if (zipBytes == null || uid == null) {
            toast("No icons yet. They may still be downloading, or this project has none.");
            return;
        }
        iconWorker.execute(() -> {
            try {
                File dir = new File(
                        android.os.Environment.getExternalStorageDirectory(), "atak/iconsets");
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
                File zipFile = new File(dir, "QC-" + uid + ".zip");
                try (FileOutputStream fos = new FileOutputStream(zipFile)) {
                    fos.write(zipBytes);
                }
                // ATAK's own import request, the same in 5.6 to 5.9. The class behind the
                // "Add Iconset" button (ImportUserIconSetSort) is gone since 5.8.
                AtakBroadcast.getInstance().sendBroadcast(
                        new Intent(IconsMapAdapter.ADD_ICONSET)
                                .putExtra("filepath", zipFile.getAbsolutePath()));
                AtakBroadcast.getInstance().sendBroadcast(
                        new Intent("com.atakmap.app.REFRESH_ICONSET"));
                getMapView().post(() -> toast("Adding the icons to ATAK's icon library"));
            } catch (Exception e) {
                getMapView().post(() -> toast("Could not save the icons: " + e.getMessage()));
            }
        });
    }

    private void applyTemplateIcon(Marker m, QuickCaptureProject.Template template) {
        String path = templateIconUris.get(template.id);
        if (path == null) return;
        try {
            m.setIcon(new Icon.Builder()
                    .setImageUri(Icon.STATE_DEFAULT, path)
                    .build());
        } catch (Exception ignored) {}
    }

    private static String extractIconsetUid(String source, String itemId) {
        if (itemId != null && itemId.matches("[0-9a-f]{32}")) return itemId;
        String key = (itemId != null && !itemId.isEmpty()) ? itemId
                   : (source != null && !source.trim().isEmpty() ? source.trim() : "quickcapture");
        try {
            byte[] hash = java.security.MessageDigest.getInstance("MD5")
                    .digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(32);
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception ignored) {
            return "00000000000000000000000000000001";
        }
    }

    private static String xmlEscape(String s) {
        return s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void send(QuickCaptureProject active, QuickCaptureProject.Template template,
                      String layerUrl, Map<String, Object> answers, GeoPoint point,
                      List<File> photos) {
        Map<String, Object> inputs = new LinkedHashMap<>(projectInputValues);
        inputs.putAll(answers);
        // Filled in now, so a retry keeps the time of the report and not of the retry.
        JSONObject attributes = active.resolveAttributes(template, inputs,
                getMapView().getDeviceCallsign(), point);
        deliver(new Report(active, template, point, attributes, layerUrl, photos));
        showCurrent();
    }

    private void retry(QuickCaptureProject.Template template) {
        List<Report> unsure = new ArrayList<>();
        for (Report report : log.failedReports(template.id)) {
            if (report.mayHaveArrived && !report.arrived) unsure.add(report);
        }
        if (unsure.isEmpty()) sendAgain(template); else askBeforeSecondCopy(template, unsure);
    }

    private void sendAgain(QuickCaptureProject.Template template) {
        for (Report report : log.takeFailed(template.id)) deliver(report);
        refreshPlates();
    }

    /**
     * ArcGIS has no safe way to send the same report twice on every layer, and guessing from the
     * map's reports could drop a real one. So the person who can look at the map decides.
     */
    private void askBeforeSecondCopy(QuickCaptureProject.Template template, List<Report> unsure) {
        final QuickCaptureProject asked = project;
        boolean photos = false;
        for (Report report : unsure) photos |= !report.photos.isEmpty();
        new AlertDialog.Builder(getMapView().getContext())
                .setTitle("Send " + template.label + " again?")
                .setMessage("The server didn't answer last time, so it may already have "
                        + (unsure.size() == 1 ? "this report" : unsure.size() + " of these reports")
                        + ". Sending again could save it twice.\n\n"
                        + "To check, open the gear and get everyone's reports."
                        + (photos ? "\n\nIts photo is only on this phone. \"It arrived\" deletes it." : ""))
                .setPositiveButton("Send again", (dialog, which) -> {
                    if (project == asked) sendAgain(template);
                })
                .setNegativeButton("It arrived", (dialog, which) -> {
                    if (project != asked) return;
                    for (Report report : unsure) log.removeFailed(template.id, report);
                    deleteReports(unsure);
                    refreshPlates();
                })
                .setNeutralButton("Cancel", null)
                .show();
    }

    private void deliver(Report report) {
        log.sending(report.template.id);
        final String tokenToUse = token;
        worker.execute(() -> {
            final boolean arrivedBefore = report.arrived;
            try {
                if (!report.arrived) {
                    report.objectId = client.addFeature(report.layerUrl, tokenToUse,
                            report.point, report.attributes);
                    report.arrived = true;
                }
            } catch (Exception e) {
                getMapView().post(() -> reportFailed(report, e));
                return;
            }
            uploadPhotos(report, tokenToUse);
            getMapView().post(() -> reportArrived(report, arrivedBefore));
            // Pull the full layer — confirms the report and shows all team reports
            try {
                final List<ArcGisQuickCaptureClient.FeatureRecord> records =
                        client.queryFeatures(report.layerUrl, tokenToUse);
                getMapView().post(() -> {
                    if (project == report.project) updateLayerMarkers(report.layerUrl, records);
                });
            } catch (Exception ignored) {}
        });
    }

    private void reportArrived(Report report, boolean arrivedBefore) {
        String label = report.template.label;
        boolean photosLeft = !report.photos.isEmpty();
        if (photosLeft) {
            toast(label + " was sent, but not its photo. Tap the button to try the photo again.");
        }
        // The project was changed or removed in the meantime: nothing to show it on.
        if (project != report.project) return;
        String id = report.template.id;
        long now = System.currentTimeMillis();
        if (arrivedBefore) {
            if (photosLeft) log.photosFailed(id, report); else log.photosSent(id);
        } else {
            if (photosLeft) log.sentWithoutPhotos(id, report, now); else log.sent(id, now);
            dropMarker(report.template, report.point, report.objectId, report.layerUrl);
        }
        refreshPlates();
    }

    private void reportFailed(Report report, Exception e) {
        String label = report.template.label;
        if (project != report.project) {
            toast(label + " wasn't sent, and its project is no longer open.");
            return;
        }
        boolean unsure = mayHaveArrived(e);
        if (unsure) report.mayHaveArrived = true;   // stays set: a later failure proves nothing
        log.failed(report.template.id, report);
        refreshPlates();
        if (unsure) {
            toast(label + ": no answer from the server. It may have arrived.");
        } else if (e instanceof IOException) {
            toast(label + " wasn't sent: no connection. Tap the button to try again.");
        } else {
            toast(label + " wasn't sent. " + e.getMessage());
        }
    }

    /** The connection broke after it was made, so ArcGIS may have saved the report. */
    private static boolean mayHaveArrived(Exception e) {
        if (!(e instanceof IOException) || e instanceof UnknownHostException
                || e instanceof ConnectException || e instanceof NoRouteToHostException) return false;
        return !(e instanceof SocketTimeoutException)
                || !String.valueOf(e.getMessage()).contains("connect");
    }

    /**
     * Attach each photo to the report. Runs on the worker thread. Uploaded photos are deleted
     * and leave the report's list; any that fail stay, for the retry.
     */
    private void uploadPhotos(Report report, String tokenToUse) {
        if (report.objectId < 0) return;   // no id came back, so there is nothing to attach to
        for (File photo : new ArrayList<>(report.photos)) {
            try {
                client.addAttachment(report.layerUrl, tokenToUse, report.objectId, photo);
                PhotoCamera.deletePhoto(photo);
                report.photos.remove(photo);
            } catch (Exception e) {
                com.atakmap.coremap.log.Log.w("QuickCapture.Photo",
                        "attachment upload failed: " + e.getMessage());
            }
        }
    }

    private void deleteReports(List<Report> reports) {
        for (Report report : reports) {
            for (File photo : report.photos) PhotoCamera.deletePhoto(photo);
        }
    }

    private String unsentWarning() {
        int count = log.failedCount();
        return count == 1 ? "One report wasn't sent yet, or is missing its photo."
                : count + " reports weren't sent yet, or are missing their photos.";
    }

    private void confirm(String question, String details, String yes, Runnable action) {
        new AlertDialog.Builder(getMapView().getContext())
                .setTitle(question)
                .setMessage(details)
                .setPositiveButton(yes, (dialog, which) -> action.run())
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── A spot on the map ─────────────────────────────────────────────────────

    private void startPlacement(QuickCaptureProject.Template template) {
        cancelPlacement();
        closeDropDown();
        showBanner(template);
        placementListener = event -> {
            android.graphics.PointF sp = event.getPointF();
            GeoPointMetaData gpm = getMapView().inverseWithElevation(sp.x, sp.y);
            GeoPoint point = gpm != null ? gpm.get() : null;
            if (point == null || !point.isValid()) return;   // off the map: let them tap again
            cancelPlacement();
            openPane();
            if (project != null) startReport(template, point);
        };
        getMapView().getMapEventDispatcher().pushListeners();
        getMapView().getMapEventDispatcher().clearListeners(MapEvent.MAP_CLICK);
        getMapView().getMapEventDispatcher().addMapEventListener(
                MapEvent.MAP_CLICK, placementListener);
    }

    private void cancelPlacement() {
        if (placementListener != null) {
            getMapView().getMapEventDispatcher().popListeners();
            placementListener = null;
        }
        if (banner != null && banner.getParent() instanceof ViewGroup) {
            ((ViewGroup) banner.getParent()).removeView(banner);
        }
        banner = null;
    }

    private void showBanner(QuickCaptureProject.Template template) {
        Context atak = getMapView().getContext();
        if (!(atak instanceof Activity)) {
            toast("Tap the map to report " + template.label);
            return;
        }
        banner = panel.mapBanner(template, v -> {
            cancelPlacement();
            openPane();
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.setMargins(dp(12), dp(68), dp(12), 0);   // below ATAK's toolbar
        ((Activity) atak).addContentView(banner, lp);
    }

    private void dropMarker(QuickCaptureProject.Template template, GeoPoint point,
                             long objectId, String layerUrl) {
        try {
            String uid = objectId >= 0 ? ownMarkerUid(layerId(layerUrl), objectId) : "qc-" + UUID.randomUUID();
            if (objectId >= 0) {
                markerObjectIds.put(uid, objectId);
                markerLayerUrls.put(uid, layerUrl);
            } else {
                tempMarkerLayers.put(uid, QuickCaptureProject.layerKey(layerUrl));
            }

            CoordinatedTime now = new CoordinatedTime();
            // Stale after 5 hours — long enough to survive a session
            CoordinatedTime stale = new CoordinatedTime(now.getMilliseconds() + 5L * 60 * 60 * 1000);

            CotEvent event = new CotEvent();
            event.setUID(uid);
            event.setType("a-f-G-U-C");
            event.setHow("m-g");
            event.setTime(now);
            event.setStart(now);
            event.setStale(stale);
            double hae = Double.isNaN(point.getAltitude()) ? CotPoint.UNKNOWN : point.getAltitude();
            event.setPoint(new CotPoint(point.getLatitude(), point.getLongitude(),
                    hae, CotPoint.UNKNOWN, CotPoint.UNKNOWN));

            CotDetail detail = new CotDetail();

            CotDetail contact = new CotDetail("contact");
            contact.setAttribute("callsign", "QC: " + template.label);
            detail.addChild(contact);

            CotDetail remarks = new CotDetail("remarks");
            remarks.setInnerText("QuickCapture: " + template.label
                    + " at " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date()));
            detail.addChild(remarks);

            // Custom icon via the imported iconset
            String filename = templateFilenames.get(template.id);
            if (filename != null && projectIconsetUid != null) {
                CotDetail usericon = new CotDetail("usericon");
                usericon.setAttribute("iconsetpath",
                        projectIconsetUid + "/QuickCapture/" + filename);
                detail.addChild(usericon);
            }

            // Persist this marker across ATAK restarts
            detail.addChild(new CotDetail("archive"));

            event.setDetail(detail);
            CotMapComponent.getInstance().getInternalDispatcher().dispatch(event, null);

            // The internal dispatcher processes synchronously on the main thread, so the
            // Marker already exists in the map group. Set its icon directly using the
            // sqlite:// URI — this doesn't depend on the iconset DB import completing first.
            String iconUri = templateIconUris.get(template.id);
            if (iconUri != null) {
                MapItem item = getMapView().getRootGroup().deepFindUID(uid);
                if (item instanceof Marker) {
                    ((Marker) item).setIcon(new Icon.Builder()
                            .setImageUri(Icon.STATE_DEFAULT, iconUri)
                            .build());
                }
            }
        } catch (Exception ignored) {}
    }

    /** The same for the same report after ATAK restarts, so it isn't drawn a second time. */
    private static String ownMarkerUid(String layerId, long objectId) {
        return "qc-" + layerId + "-" + objectId;
    }

    private static String layerId(String layerUrl) {
        return extractIconsetUid(QuickCaptureProject.layerKey(layerUrl), null);
    }

    /**
     * Show a layer's reports, each once and under the button that made it. Several buttons can
     * share a layer. A report this phone sent keeps the marker it already has.
     */
    private void updateLayerMarkers(String layerUrl,
                                    List<ArcGisQuickCaptureClient.FeatureRecord> records) {
        String layer = QuickCaptureProject.layerKey(layerUrl);
        for (Iterator<Map.Entry<String, String>> it = tempMarkerLayers.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, String> temp = it.next();
            if (!layer.equals(temp.getValue())) continue;
            MapItem item = getMapView().getRootGroup().deepFindUID(temp.getKey());
            if (item != null) item.removeFromGroup();
            it.remove();
        }
        String id = layerId(layerUrl);
        String prefix = "qcl-" + id + "-";
        List<String> stale = new ArrayList<>();
        for (String uid : layerMarkers.keySet()) {
            if (uid.startsWith(prefix)) stale.add(uid);
        }
        for (String uid : stale) {
            Marker m = layerMarkers.remove(uid);
            if (m != null) getMapView().getRootGroup().removeItem(m);
        }
        for (int i = 0; i < records.size(); i++) {
            ArcGisQuickCaptureClient.FeatureRecord rec = records.get(i);
            GeoPoint point = new GeoPoint(rec.lat, rec.lon);
            if (rec.objectId >= 0) {
                String ownUid = ownMarkerUid(id, rec.objectId);
                MapItem own = getMapView().getRootGroup().deepFindUID(ownUid);
                if (own instanceof Marker) {
                    GeoPoint shown = ((Marker) own).getPoint();
                    // Moved in ArcGIS or on another phone. Otherwise keep the point and its height.
                    if (Math.abs(shown.getLatitude() - rec.lat) > 1e-6
                            || Math.abs(shown.getLongitude() - rec.lon) > 1e-6) {
                        ((Marker) own).setPoint(point);
                    }
                    markerObjectIds.put(ownUid, rec.objectId);
                    markerLayerUrls.put(ownUid, layerUrl);
                    continue;
                }
            }
            QuickCaptureProject.Template template = project.templateFor(layerUrl, rec.attributes);
            String name = "QC: " + (template == null ? "Report" : template.label);
            String uid = prefix + (rec.objectId >= 0 ? rec.objectId : i);
            try {
                Marker m = new Marker(point, uid);
                m.setType("a-f-G-U-C");
                m.setTitle(name);
                m.setMetaString("callsign", name);
                m.setMetaInteger("color", template == null
                        ? Color.LTGRAY : PlateColor.parse(template.color));
                m.setMetaString("remarks", "Synced from Feature Layer"
                        + (rec.objectId >= 0 ? " #" + rec.objectId : ""));
                m.setMetaBoolean("removable", false);
                if (template != null) applyTemplateIcon(m, template);
                getMapView().getRootGroup().addItem(m);
                layerMarkers.put(uid, m);
            } catch (Exception ignored) {}
        }
    }

    @Override public void onGetReports() {
        final QuickCaptureProject active = project;
        if (active == null) return;
        showCurrent();
        if (panel.page() == CapturePanel.Page.HOME) panel.setNote("Getting reports");
        worker.execute(() -> {
            // Once per layer, however many buttons report to it.
            Map<String, String> layers = new LinkedHashMap<>();
            for (QuickCaptureProject.Template template : active.templates) {
                if (!active.hasCaptureTarget(template)) continue;
                String url = active.dataSources.get(template.dataSourceId);
                layers.put(QuickCaptureProject.layerKey(url), url);
            }
            int asked = layers.size();
            int answered = 0;
            for (String url : layers.values()) {
                try {
                    final List<ArcGisQuickCaptureClient.FeatureRecord> records =
                            client.queryFeatures(url, token);
                    getMapView().post(() -> {
                        if (project == active) updateLayerMarkers(url, records);
                    });
                    answered++;
                } catch (Exception ignored) {}
            }
            final String result = answered == 0 ? "Couldn't get the reports. Check the connection."
                    : answered < asked ? "Some reports are on your map. Others couldn't be read."
                    : "Everyone's reports are on your map";
            getMapView().post(() -> {
                if (project != active) return;
                refreshPlates();
                toast(result);
            });
        });
    }

    private void restore() {
        String source = preferences().getString("source", "");
        token = preferences().getString("token", "");
        if (source.isEmpty()) showCurrent();
        else load(source, token);
    }

    @Override public void onRemoveProject() {
        if (project == null) return;
        confirm("Remove " + project.title + "?",
                (log.failedCount() > 0 ? unsentWarning() + " Removing the project deletes that.\n\n" : "")
                        + "You need its code or link to open it again.",
                "Remove", this::removeProject);
    }

    private void removeProject() {
        leaveForm();
        deleteReports(log.takeAllFailed());
        log.clear();
        project = null;
        token = "";
        triedSource = "";
        triedToken = "";
        projectInputValues.clear();
        panel.clearHome();
        preferences().edit().clear().apply();
        tokenDeclinedHosts.clear();
        for (Marker m : layerMarkers.values()) getMapView().getRootGroup().removeItem(m);
        layerMarkers.clear();
        tempMarkerLayers.clear();
        markerObjectIds.clear();
        markerLayerUrls.clear();
        templateIconUris.clear();
        projectIconsetUid = null;
        iconsetZip = null;
        iconsetPngBytes.clear();
        templateFilenames.clear();
        showCurrent();
    }

    /**
     * Ask whether the saved ArcGIS token may go to {@code host} (an https host outside ArcGIS
     * Online that a project or QR code pointed at). Runs on the worker thread and waits for the
     * answer; "Send token" is remembered for that host until the project is cleared.
     */
    private boolean approveTokenHost(String host) {
        if (host == null || host.isEmpty()) return false;
        Set<String> approved = preferences().getStringSet(PREF_TOKEN_HOSTS, null);
        if (approved != null && approved.contains(host)) return true;
        if (tokenDeclinedHosts.contains(host)) return false;
        // Never block the UI thread waiting for a dialog it would have to show.
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) return false;

        final CountDownLatch answered = new CountDownLatch(1);
        final AtomicBoolean allow = new AtomicBoolean(false);
        getMapView().post(() -> new AlertDialog.Builder(getMapView().getContext())
                .setTitle("Send ArcGIS token to " + host + "?")
                .setMessage("This project sends data to " + host + ", which is not ArcGIS Online.\n\n"
                        + "Only send your ArcGIS token if you trust " + host + " (for example, your "
                        + "organization's ArcGIS Enterprise portal). Anyone who receives the token "
                        + "can act as you in ArcGIS until it expires.\n\n"
                        + "\"Send without token\" still works for public layers.")
                .setPositiveButton("Send token", (d, w) -> {
                    Set<String> hosts = new HashSet<>();
                    Set<String> saved = preferences().getStringSet(PREF_TOKEN_HOSTS, null);
                    if (saved != null) hosts.addAll(saved);
                    hosts.add(host);
                    preferences().edit().putStringSet(PREF_TOKEN_HOSTS, hosts).apply();
                    allow.set(true);
                    answered.countDown();
                })
                .setNegativeButton("Send without token", (d, w) -> {
                    tokenDeclinedHosts.add(host);
                    answered.countDown();
                })
                .setOnCancelListener(d -> {
                    tokenDeclinedHosts.add(host);
                    answered.countDown();
                })
                .show());
        try {
            if (!answered.await(2, TimeUnit.MINUTES)) return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        return allow.get();
    }

    private SharedPreferences preferences() {
        return getMapView().getContext().getSharedPreferences("quickcapture", Context.MODE_PRIVATE);
    }

    private void openExternalLink(String rawUrl) {
        String fallback = rawUrl;
        Uri uri = Uri.parse(rawUrl);
        if ("arcgis-survey123".equalsIgnoreCase(uri.getScheme())) {
            String itemId = uri.getQueryParameter("itemId");
            if (itemId == null) itemId = uri.getQueryParameter("itemid");
            if (itemId != null) {
                fallback = "https://survey123.arcgis.app/?itemID=" + itemId;
            }
        }

        if (tryOpenUrl(rawUrl)) return;
        if (!fallback.equals(rawUrl) && tryOpenUrl(fallback)) return;
        toast("No app or browser is available to open this link");
    }

    private void showReferenceLink(QuickCaptureProject.Template template) {
        new AlertDialog.Builder(getMapView().getContext())
                .setTitle(template.label)
                .setMessage("This button opens a web page or another app. It sends no report.\n\n"
                        + template.url)
                .setNegativeButton("Close", null)
                .setPositiveButton("Open link", (dialog, which) -> openExternalLink(template.url))
                .show();
    }

    private boolean tryOpenUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getMapView().getContext().startActivity(intent);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private int dp(int value) {
        return Math.round(value * pluginContext.getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(getMapView().getContext(), message == null ? "Operation failed" : message,
                Toast.LENGTH_LONG).show();
    }

    @Override public void disposeImpl() {
        cancelPlacement();
        getMapView().removeCallbacks(refreshPlates);
        if (dragSyncListener != null) {
            getMapView().getMapEventDispatcher().removeMapEventListener(
                    MapEvent.ITEM_DRAG_DROPPED, dragSyncListener);
            dragSyncListener = null;
        }
        worker.shutdownNow();
        iconWorker.shutdownNow();
    }
    @Override public void onDropDownSelectionRemoved() {}
    @Override public void onDropDownVisible(boolean visible) {
        if (visible && placementListener != null) cancelPlacement();
    }
    @Override public void onDropDownSizeChanged(double width, double height) {}
    @Override public void onDropDownClose() {}
}
