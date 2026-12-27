package com.atakmap.android.plugintemplate;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.atakmap.android.plugintemplate.qc.PhotoRule;
import com.atakmap.coremap.filesystem.FileSystemUtils;
import com.atakmap.coremap.log.Log;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The photo step of a capture: takes photos with the <b>device's own camera app</b>
 * ({@link MediaStore#ACTION_IMAGE_CAPTURE}), so the operator gets the phone's full camera
 * (focus, zoom, flash, HDR) instead of a fixed-size in-plugin preview.
 *
 * <p>A plugin can't receive {@code onActivityResult}, so the result is picked up another
 * way: the camera app writes to a file we name, and when this dialog gets focus back
 * (the operator returns to ATAK) the file is checked. A non-empty file is a photo; an
 * empty or missing one means the operator backed out of the camera.</p>
 *
 * <p>The photo file is shared with the camera app through ATAK's own FileProvider
 * ({@code com.atakmap.android.util.FileProviderHelper}), looked up by reflection so a
 * missing helper shows a message instead of crashing. Photos are written under ATAK's
 * {@code tools/quickcapture/photos} folder and deleted once uploaded.</p>
 */
final class DevicePhotoDialog {

    private static final String TAG = "QuickCapture.Photo";
    private static final int THUMB_DP = 72;

    interface Callback {
        /** Submit with these photos (possibly none, when the photo was optional). */
        void onSubmit(List<File> photos);
    }

    private final Context atakContext;
    private final Context pluginContext;
    private final String label;
    private final PhotoRule rule;
    private final Callback callback;
    private final List<File> photos = new ArrayList<>();

    private AlertDialog dialog;
    private LinearLayout thumbs;
    private TextView hint;
    private Button takeButton;
    /** The file the camera app was asked to write; null when no camera is open. */
    private File pending;

    DevicePhotoDialog(Context atakContext, Context pluginContext, String label,
                      PhotoRule rule, Callback callback) {
        this.atakContext = atakContext;
        this.pluginContext = pluginContext;
        this.label = label;
        this.rule = rule;
        this.callback = callback;
    }

    void show() {
        LinearLayout body = new LinearLayout(pluginContext);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        body.setPadding(pad, dp(8), pad, dp(4));

        hint = new TextView(pluginContext);
        hint.setTextColor(Color.LTGRAY);
        hint.setTextSize(13);
        body.addView(hint);

        HorizontalScrollView strip = new HorizontalScrollView(pluginContext);
        thumbs = new LinearLayout(pluginContext);
        thumbs.setOrientation(LinearLayout.HORIZONTAL);
        strip.addView(thumbs);
        body.addView(strip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(THUMB_DP + 12)));

        takeButton = new Button(pluginContext);
        takeButton.setText("Take photo");
        takeButton.setOnClickListener(v -> openCamera());
        body.addView(takeButton);

        dialog = new AlertDialog.Builder(atakContext)
                .setTitle("Photo: " + label)
                .setView(body)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Submit", null)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (!rule.canSubmit(photos.size())) return;
                dialog.dismiss();
                callback.onSubmit(new ArrayList<>(photos));
            });
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
                dialog.dismiss();
                discardAll();
            });
            // Back from the camera app: the dialog's window regains focus.
            dialog.getWindow().getDecorView().getViewTreeObserver().addOnWindowFocusChangeListener(
                    new ViewTreeObserver.OnWindowFocusChangeListener() {
                        @Override public void onWindowFocusChanged(boolean hasFocus) {
                            if (hasFocus) collectPending();
                        }
                    });
            refresh();
        });
        dialog.setOnCancelListener(d -> discardAll());   // back key
        dialog.show();
    }

    private void openCamera() {
        if (pending != null || !rule.canTakeMore(photos.size())) return;
        File dir = FileSystemUtils.getItem("tools/quickcapture/photos");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            toast("Can't create the photo folder");
            return;
        }
        File file = new File(dir, "qc_" + System.currentTimeMillis() + ".jpg");
        Uri uri = shareableUri(file);
        if (uri == null) {
            toast("This ATAK version can't hand a file to the camera app");
            return;
        }
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, uri);
        intent.setClipData(ClipData.newRawUri("photo", uri));
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            pending = file;
            atakContext.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            pending = null;
            toast("No camera app found on this device");
        } catch (SecurityException e) {
            // ATAK declares CAMERA, so Android refuses the camera intent until it's granted.
            pending = null;
            toast("Allow ATAK to use the camera (Android Settings → Apps → ATAK), then try again");
        }
    }

    /** Called when the dialog regains focus: keep the photo if the camera app wrote one. */
    private void collectPending() {
        File file = pending;
        if (file == null) return;
        pending = null;
        if (file.isFile() && file.length() > 0) {
            photos.add(file);
            addThumb(file);
        } else if (file.exists() && !file.delete()) {
            Log.w(TAG, "could not remove empty photo file");
        }
        refresh();
    }

    private void refresh() {
        int n = photos.size();
        String need = rule.mode == PhotoRule.Mode.REQUIRED
                ? "A photo is required for this button."
                : "A photo is optional for this button.";
        String count = rule.maxPhotos > 1
                ? String.format(Locale.US, " %d of up to %d taken.", n, rule.maxPhotos)
                : (n > 0 ? " Photo taken." : "");
        hint.setText(need + count);
        takeButton.setEnabled(rule.canTakeMore(n));
        takeButton.setText(n == 0 ? "Take photo" : "Take another photo");
        if (dialog != null && dialog.getButton(AlertDialog.BUTTON_POSITIVE) != null) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(rule.canSubmit(n));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(
                    n == 0 ? "Submit without photo" : "Submit");
        }
    }

    private void addThumb(File file) {
        ImageView view = new ImageView(pluginContext);
        int size = dp(THUMB_DP);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.setMargins(0, dp(6), dp(6), dp(6));
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap bmp = decodeThumb(file, size);
        if (bmp != null) view.setImageBitmap(bmp);
        else view.setBackgroundColor(Color.DKGRAY);
        thumbs.addView(view, lp);
    }

    /** Decode a small copy of the photo: a full-size camera JPEG can be 50+ MB decoded. */
    private static Bitmap decodeThumb(File file, int px) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        int sample = 1;
        while (bounds.outWidth / (sample * 2) >= px && bounds.outHeight / (sample * 2) >= px)
            sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
    }

    private void discardAll() {
        for (File f : photos) deletePhoto(f);
        photos.clear();
        if (pending != null) { deletePhoto(pending); pending = null; }
    }

    static void deletePhoto(File f) {
        if (f != null && f.exists() && !f.delete()) Log.w(TAG, "could not delete " + f.getName());
    }

    /** A content:// URI for {@code file} through ATAK's FileProvider, or null. */
    private Uri shareableUri(File file) {
        try {
            Class<?> helper = Class.forName("com.atakmap.android.util.FileProviderHelper");
            Method fromFile = helper.getMethod("fromFile", Context.class, File.class);
            Object uri = fromFile.invoke(null, atakContext, file);
            return uri instanceof Uri ? (Uri) uri : null;
        } catch (Throwable t) {
            Log.w(TAG, "FileProviderHelper unavailable: " + t);
            return null;
        }
    }

    private int dp(int value) {
        return Math.round(value * pluginContext.getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(atakContext, message, Toast.LENGTH_LONG).show();
    }
}
