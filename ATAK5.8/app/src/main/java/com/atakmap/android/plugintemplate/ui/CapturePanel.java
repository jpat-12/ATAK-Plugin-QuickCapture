package com.atakmap.android.plugintemplate.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.atakmap.android.plugintemplate.qc.PhotoRule;
import com.atakmap.android.plugintemplate.qc.QuickCaptureProject;
import com.atakmap.android.quickcapture.plugin.R;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything QuickCapture shows in ATAK's side pane, one page at a time. It only draws and
 * reports taps: what a tap does is decided by the {@link Listener}.
 */
public final class CapturePanel extends FrameLayout {

    public interface Listener {
        void onScan();
        void onPasteLink();
        void onOpenLink(String link, String token);
        void onTryAgain();
        void onGear();
        void onBack();
        void onGetReports();
        void onAddIcons();
        void onOpenAnother();
        void onRemoveProject();
        void onSpotMode(boolean spotOnMap);
        void onPlate(QuickCaptureProject.Template template);
        void onPlateHeld(QuickCaptureProject.Template template);
        /** ATAK's window has focus again, such as after the camera app. */
        void onWindowBack();
    }

    public enum Page { FIRST, OPENING, FAILED, LINK, HOME, PROJECT, FORM }

    private final Look look;
    private final Listener listener;
    private final Map<String, Plate> plates = new LinkedHashMap<>();
    private final Map<String, Bitmap> icons = new LinkedHashMap<>();
    private final ViewTreeObserver.OnGlobalLayoutListener keyboardWatch = this::makeRoomForKeyboard;
    private Page page;
    private QuickCaptureProject homeProject;
    private View home;
    private TextView homeNote;
    private View herePart;
    private View spotPart;

    public CapturePanel(Context context, Listener listener) {
        super(context);
        this.look = new Look(context);
        this.listener = listener;
        setBackgroundColor(Look.PANE);
        setClickable(true);   // taps on empty space must not reach the map
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) listener.onWindowBack();
    }

    // ── The keyboard ────────────────────────────────────────────────────────

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnGlobalLayoutListener(keyboardWatch);
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnGlobalLayoutListener(keyboardWatch);
        setPadding(0, 0, 0, 0);
        super.onDetachedFromWindow();
    }

    /**
     * ATAK keeps its window at full size behind the keyboard, which would hide the button at the
     * bottom of a page. So the page ends where the keyboard starts, and gives up its title bar
     * when little room is left, as with the phone sideways.
     */
    private void makeRoomForKeyboard() {
        int covered = coveredByKeyboard();
        if (covered != getPaddingBottom()) setPadding(0, 0, 0, covered);
        View shown = getChildAt(0);
        if (!(shown instanceof LinearLayout)) return;
        boolean tight = covered > 0 && getHeight() - covered < look.dp(230);
        View bar = ((LinearLayout) shown).getChildAt(0);
        if (bar != null) bar.setVisibility(tight ? GONE : VISIBLE);
    }

    private int coveredByKeyboard() {
        View root = getRootView();
        Rect visible = new Rect();
        getWindowVisibleDisplayFrame(visible);
        if (!(root instanceof ViewGroup) || visible.isEmpty()) return 0;
        int[] onScreen = new int[2];
        int[] inWindow = new int[2];
        getLocationOnScreen(onScreen);
        getLocationInWindow(inWindow);
        int keyboardTop = visible.bottom - (onScreen[1] - inWindow[1]);
        if (Build.VERSION.SDK_INT >= 30 && getRootWindowInsets() != null) {
            keyboardTop = Math.min(keyboardTop, root.getHeight()
                    - getRootWindowInsets().getInsets(WindowInsets.Type.ime()).bottom);
        }
        // Measured from the root, because Android may have shifted the window for the keyboard.
        Rect mine = new Rect(0, 0, getWidth(), getHeight());
        ((ViewGroup) root).offsetDescendantRectToMyCoords(this, mine);
        int covered = Math.min(getHeight(), mine.bottom - keyboardTop);
        return covered < look.dp(100) ? 0 : covered;   // less is a system bar, not a keyboard
    }

    public Page page() {
        return page;
    }

    private void show(Page page, View view) {
        this.page = page;
        removeAllViews();
        addView(view, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    // ── No project yet ──────────────────────────────────────────────────────

    public void showFirst(boolean canGoBack) {
        showStart(Page.FIRST, canGoBack, "Scan the code your organization gave you. "
                + "Its report buttons show up here.");
    }

    public void showOpening() {
        showStart(Page.OPENING, false, "Opening your project. This needs a connection.");
    }

    public void showOpenFailed(String reason) {
        showStart(Page.FAILED, false, "The project didn't open. " + reason);
    }

    private void showStart(Page which, boolean canGoBack, String words) {
        LinearLayout column = look.column();
        column.addView(look.titleBar("QuickCapture", canGoBack ? v -> listener.onBack() : null),
                Look.wide());

        LinearLayout row = new LinearLayout(look.context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(look.dp(24), look.dp(12), look.dp(24), look.dp(12));
        ImageView code = look.icon(R.drawable.qc_ic_qr_code, Look.INK);
        int pad = look.dp(15);
        code.setPadding(pad, pad, pad, pad);
        code.setBackground(look.box(Look.TEXT, 9));
        row.addView(code, new LinearLayout.LayoutParams(look.dp(104), look.dp(104)));

        LinearLayout side = look.column();
        TextView text = look.text(words, 19, Look.TEXT, look.medium);
        text.setLineSpacing(0, 1.15f);
        side.addView(text, Look.wide());
        if (which != Page.OPENING) {
            boolean failed = which == Page.FAILED;
            View main = failed ? look.mainButton(R.drawable.qc_ic_refresh_cw, "Try again")
                    : look.mainButton(R.drawable.qc_ic_scan_line, "Scan project code");
            main.setOnClickListener(v -> {
                if (failed) listener.onTryAgain(); else listener.onScan();
            });
            LinearLayout.LayoutParams mainLp = Look.wide();
            mainLp.topMargin = look.dp(16);
            side.addView(main, mainLp);
            View second = look.secondButton(failed ? "Open another project" : "Paste a link instead");
            second.setOnClickListener(v -> {
                if (failed) listener.onOpenAnother(); else listener.onPasteLink();
            });
            LinearLayout.LayoutParams secondLp = Look.wide();
            secondLp.topMargin = look.dp(10);
            side.addView(second, secondLp);
        }
        LinearLayout.LayoutParams sideLp = Look.fill();
        sideLp.leftMargin = look.dp(22);
        row.addView(side, sideLp);

        ScrollView scroll = new ScrollView(look.context);
        scroll.setFillViewport(true);
        scroll.addView(row);
        column.addView(scroll, Look.fillHeight());
        show(which, column);
    }

    public void showLink(String link, String token) {
        LinearLayout column = look.column();
        column.addView(look.titleBar("Paste a link", v -> listener.onBack()), Look.wide());

        LinearLayout body = look.column();
        body.setPadding(look.dp(16), look.dp(10), look.dp(16), look.dp(4));
        EditText linkField = ReportForm.field(look, "");
        linkField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        linkField.setTypeface(look.medium);
        linkField.setText(link);
        addField(body, "Project link or item ID", "", linkField);
        EditText tokenField = ReportForm.field(look, "Leave empty if the project is public");
        tokenField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        tokenField.setTypeface(look.medium);
        tokenField.setText(token);
        addField(body, "Access token", "only for a private project", tokenField);
        ScrollView scroll = new ScrollView(look.context);
        scroll.addView(body);
        column.addView(scroll, Look.fillHeight());

        LinearLayout footer = look.column();
        footer.setBackgroundColor(Look.BAR);
        footer.setPadding(look.dp(16), look.dp(8), look.dp(16), look.dp(10));
        View open = look.mainButton(0, "Open project");
        open.setOnClickListener(v -> listener.onOpenLink(
                linkField.getText().toString(), tokenField.getText().toString()));
        footer.addView(open, Look.wide());
        column.addView(footer, Look.wide());
        show(Page.LINK, column);
    }

    private void addField(LinearLayout body, String name, String note, EditText field) {
        LinearLayout row = new LinearLayout(look.context);
        row.addView(look.text(name, 17, Look.TEXT, look.semiBold));
        LinearLayout.LayoutParams noteLp = Look.fill();
        noteLp.leftMargin = look.dp(8);
        row.addView(look.text(note, 17, Look.QUIET, look.medium), noteLp);
        LinearLayout.LayoutParams rowLp = Look.wide();
        rowLp.bottomMargin = look.dp(6);
        body.addView(row, rowLp);
        LinearLayout.LayoutParams fieldLp = Look.wide();
        fieldLp.bottomMargin = look.dp(12);
        field.setContentDescription(name);
        body.addView(field, fieldLp);
    }

    // ── The project's buttons ───────────────────────────────────────────────

    /** Shows the report buttons; they keep their icons, states and scroll position. */
    public void showHome(QuickCaptureProject project) {
        if (home == null || homeProject != project) {
            homeProject = project;
            home = buildHome(project);
        }
        show(Page.HOME, home);
    }

    /** Forget the current project's buttons. */
    public void clearHome() {
        home = null;
        homeProject = null;
        plates.clear();
        icons.clear();
    }

    private View buildHome(QuickCaptureProject project) {
        plates.clear();
        LinearLayout column = look.column();
        LinearLayout bar = look.titleBar(project.title, null);
        homeNote = look.text("", 17, Look.QUIET, look.medium);
        LinearLayout.LayoutParams noteLp = Look.wrap();
        noteLp.leftMargin = look.dp(8);
        noteLp.rightMargin = look.dp(8);
        bar.addView(homeNote, noteLp);
        bar.addView(gear());
        column.addView(bar, Look.wide());

        boolean tablet = look.context.getResources().getConfiguration().smallestScreenWidthDp >= 600;
        LinearLayout body = look.column();
        body.setPadding(look.dp(10), 0, look.dp(10), look.dp(10));
        Map<String, List<QuickCaptureProject.Template>> groups = new LinkedHashMap<>();
        for (QuickCaptureProject.Template template : project.templates) {
            String group = template.group == null ? "" : template.group;
            groups.computeIfAbsent(group, key -> new ArrayList<>()).add(template);
        }
        for (Map.Entry<String, List<QuickCaptureProject.Template>> group : groups.entrySet()) {
            String heading = group.getKey().isEmpty() && groups.size() > 1 ? "Other" : group.getKey();
            if (heading.isEmpty()) {
                View space = new View(look.context);
                body.addView(space, new LinearLayout.LayoutParams(1, look.dp(10)));
            } else {
                TextView label = look.text(heading, 17, Look.QUIET, look.semiBold);
                label.setPadding(look.dp(4), look.dp(9), look.dp(4), look.dp(7));
                body.addView(label, Look.wide());
            }
            addRows(body, project, group.getValue(), project.columnsFor(group.getKey()), tablet);
        }
        ScrollView scroll = new ScrollView(look.context);
        scroll.addView(body);
        column.addView(scroll, Look.fillHeight());
        column.addView(spotSwitch(), Look.wide());
        return column;
    }

    private ImageView gear() {
        ImageView gear = look.iconButton(R.drawable.qc_ic_settings, Look.TEXT, 27, "Project settings");
        gear.setOnClickListener(v -> listener.onGear());
        return gear;
    }

    private void addRows(LinearLayout body, QuickCaptureProject project,
                         List<QuickCaptureProject.Template> templates, int columns, boolean tablet) {
        int gap = look.dp(8);
        LinearLayout row = null;
        for (int i = 0; i < templates.size(); i++) {
            QuickCaptureProject.Template template = templates.get(i);
            if (i % columns == 0) {
                row = new LinearLayout(look.context);
                row.setBaselineAligned(false);
                LinearLayout.LayoutParams rowLp = Look.wide();
                if (i > 0) rowLp.topMargin = gap;
                body.addView(row, rowLp);
            }
            Plate plate = new Plate(look, template.label, PlateColor.parse(template.color),
                    project.isReferenceLink(template), columns > 2, tablet);
            plate.setIcon(icons.get(template.id));
            plate.setOnClickListener(v -> listener.onPlate(template));
            plate.setOnLongClickListener(v -> {
                listener.onPlateHeld(template);
                return true;
            });
            plates.put(template.id, plate);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            if (i % columns > 0) lp.leftMargin = gap;
            row.addView(plate, lp);
        }
        // Keep the last row's buttons as wide as the others.
        for (int i = templates.size(); row != null && i % columns != 0; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            lp.leftMargin = gap;
            row.addView(new View(look.context), lp);
        }
    }

    private View spotSwitch() {
        LinearLayout bar = look.bar(Look.BAR);
        bar.setMinimumHeight(look.dp(64));
        bar.setPadding(look.dp(14), look.dp(8), look.dp(10), look.dp(8));
        bar.addView(look.text("Report at", 17, Look.QUIET, look.medium));
        LinearLayout track = new LinearLayout(look.context);
        track.setBackground(look.box(Look.TRACK, 8));
        track.setPadding(look.dp(3), look.dp(3), look.dp(3), look.dp(3));
        FrameLayout here = new FrameLayout(look.context);
        FrameLayout spot = new FrameLayout(look.context);
        herePart = here;
        spotPart = spot;
        here.setOnClickListener(v -> listener.onSpotMode(false));
        spot.setOnClickListener(v -> listener.onSpotMode(true));
        // The second half has the longer words, so it gets a little more room.
        track.addView(here, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 43));
        track.addView(spot, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 57));
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(0, look.dp(48), 1f);
        trackLp.leftMargin = look.dp(12);
        bar.addView(track, trackLp);
        setSpotMode(false);
        return bar;
    }

    public void setSpotMode(boolean spotOnMap) {
        if (herePart == null) return;
        half((FrameLayout) herePart, R.drawable.qc_ic_locate_fixed, "My position", !spotOnMap);
        half((FrameLayout) spotPart, R.drawable.qc_ic_map_pin, "A spot on the map", spotOnMap);
    }

    private void half(FrameLayout part, int icon, String label, boolean on) {
        part.removeAllViews();
        LinearLayout face = look.button(icon, 21, label, 17, look.plateSemiBold,
                on ? Look.TEXT : 0, on ? Look.INK : Look.TEXT, 6);
        face.setPadding(look.dp(4), 0, look.dp(4), 0);
        ((LinearLayout.LayoutParams) face.getChildAt(1).getLayoutParams()).leftMargin = look.dp(6);
        face.setDuplicateParentStateEnabled(true);
        face.setFocusable(false);
        part.addView(face, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        part.setContentDescription(label);
        part.setSelected(on);
    }

    /** The quiet words beside the gear, such as "3 sent". */
    public void setNote(String note) {
        if (homeNote != null) homeNote.setText(note);
    }

    public void setPlate(String templateId, ReportLog.State state, String text) {
        Plate plate = plates.get(templateId);
        if (plate != null) plate.setStatus(state, text);
    }

    public void setIcon(String templateId, Bitmap icon) {
        icons.put(templateId, icon);
        Plate plate = plates.get(templateId);
        if (plate != null) plate.setIcon(icon);
    }

    // ── Questions and photo ─────────────────────────────────────────────────

    public ReportForm showReport(QuickCaptureProject.Template template,
                                 List<QuickCaptureProject.UserInput> inputs, PhotoRule rule,
                                 ReportForm.Listener formListener) {
        ReportForm form = new ReportForm(look, template.label, PlateColor.parse(template.color),
                icons.get(template.id), inputs, rule, "Send report", true, null, formListener);
        show(Page.FORM, form);
        return form;
    }

    /** Questions the project asks once, before its buttons can be used. */
    public void showProjectQuestions(QuickCaptureProject project, ReportForm.Listener formListener) {
        show(Page.FORM, new ReportForm(look, project.title, null, null, project.projectInputs(),
                PhotoRule.NONE, "Continue", false, gear(), formListener));
    }

    // ── Gear page ───────────────────────────────────────────────────────────

    public void showProject(String title) {
        LinearLayout column = look.column();
        column.addView(look.titleBar(title, v -> listener.onBack()), Look.wide());
        LinearLayout body = look.column();
        body.setPadding(look.dp(10), 0, look.dp(10), 0);
        addRow(body, R.drawable.qc_ic_refresh_cw, "Get everyone's reports",
                "Puts the newest ones on your map", Look.TEXT, v -> listener.onGetReports());
        addRow(body, R.drawable.qc_ic_map_pin_plus, "Add these icons to ATAK",
                "Use them for your own points too", Look.TEXT, v -> listener.onAddIcons());
        addRow(body, R.drawable.qc_ic_scan_line, "Open another project",
                "Scan a code or paste a link", Look.TEXT, v -> listener.onOpenAnother());
        addRow(body, R.drawable.qc_ic_trash_2, "Remove this project",
                "Also forgets the link and token", Look.WARN, v -> listener.onRemoveProject());
        ScrollView scroll = new ScrollView(look.context);
        scroll.addView(body);
        column.addView(scroll, Look.fillHeight());
        show(Page.PROJECT, column);
    }

    private void addRow(LinearLayout body, int icon, String name, String what, int color,
                        OnClickListener tap) {
        if (body.getChildCount() > 0) {
            View line = new View(look.context);
            line.setBackgroundColor(Look.LINE);
            body.addView(line, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, look.dp(1))));
        }
        LinearLayout row = new LinearLayout(look.context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(look.dp(74));
        row.setBackground(look.pressable(look.box(0, 4), color, 4));
        row.setPadding(look.dp(10), look.dp(8), look.dp(10), look.dp(8));
        row.setFocusable(true);
        row.addView(look.icon(icon, color), new LinearLayout.LayoutParams(look.dp(26), look.dp(26)));
        LinearLayout words = look.column();
        words.addView(look.text(name, 19, color, look.semiBold));
        LinearLayout.LayoutParams whatLp = Look.wrap();
        whatLp.topMargin = look.dp(3);
        words.addView(look.text(what, 16, Look.QUIET, look.medium), whatLp);
        LinearLayout.LayoutParams wordsLp = Look.fill();
        wordsLp.leftMargin = look.dp(16);
        row.addView(words, wordsLp);
        row.setOnClickListener(tap);
        body.addView(row, Look.wide());
    }

    // ── Over the map ────────────────────────────────────────────────────────

    /** The message shown over the map while the user picks a spot. */
    public View mapBanner(QuickCaptureProject.Template template, OnClickListener cancel) {
        LinearLayout banner = new LinearLayout(look.context);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setBackground(look.box(Look.BAR, 10));
        banner.setElevation(look.dp(4));
        banner.setClickable(true);
        banner.setPadding(look.dp(10), look.dp(8), look.dp(8), look.dp(8));
        Bitmap icon = icons.get(template.id);
        if (icon != null) {
            ImageView sign = new ImageView(look.context);
            sign.setImageBitmap(icon);
            banner.addView(sign, new LinearLayout.LayoutParams(look.dp(44), look.dp(44)));
        }
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = look.dp(10);
        banner.addView(look.text("Tap the map to report " + template.label, 20, Look.TEXT,
                look.semiBold), textLp);
        LinearLayout stop = look.secondButton("Cancel");
        stop.setPadding(look.dp(18), 0, look.dp(18), 0);
        stop.setOnClickListener(cancel);
        LinearLayout.LayoutParams stopLp = Look.wrap();
        stopLp.leftMargin = look.dp(20);
        banner.addView(stop, stopLp);
        return banner;
    }
}
