package com.atakmap.android.plugintemplate;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.MediaStore;
import android.widget.Toast;

import com.atakmap.android.plugintemplate.qc.PhotoRule;
import com.atakmap.coremap.filesystem.FileSystemUtils;
import com.atakmap.coremap.log.Log;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * The photos of one report, taken with the <b>device's own camera app</b>
 * ({@link MediaStore#ACTION_IMAGE_CAPTURE}), so the operator gets the phone's full camera
 * (focus, zoom, flash, HDR) instead of a fixed-size in-plugin preview.
 *
 * <p>A plugin can't receive {@code onActivityResult}, so the result is picked up another
 * way: the camera app writes to a file we name, and when ATAK's window gets focus back the
 * file is checked ({@link #collect}). A non-empty file is a photo; an empty or missing one
 * means the operator backed out of the camera.</p>
 *
 * <p>The photo file is shared with the camera app through ATAK's own FileProvider
 * ({@code com.atakmap.android.util.FileProviderHelper}), looked up by reflection so a
 * missing helper shows a message instead of crashing. Photos are written under ATAK's
 * {@code tools/quickcapture/photos} folder and deleted once uploaded.</p>
 */
final class PhotoCamera {

    private static final String TAG = "QuickCapture.Photo";

    private final Context atakContext;
    private final PhotoRule rule;
    private final Runnable changed;
    private final List<File> photos = new ArrayList<>();
    /** The file the camera app was asked to write; null when no camera is open. */
    private File pending;

    PhotoCamera(Context atakContext, PhotoRule rule, Runnable changed) {
        this.atakContext = atakContext;
        this.rule = rule;
        this.changed = changed;
    }

    List<File> photos() {
        return new ArrayList<>(photos);
    }

    /** A small copy of the last photo, or null. */
    Bitmap lastThumb(int px) {
        return photos.isEmpty() ? null : decodeThumb(photos.get(photos.size() - 1), px);
    }

    void takePhoto() {
        if (pending != null) return;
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

    /**
     * Call when ATAK's window has focus again: keep the photo if the camera app wrote one. At
     * the limit it replaces the last one, so a bad photo can be taken again.
     */
    void collect() {
        File file = pending;
        if (file == null) return;
        pending = null;
        if (file.isFile() && file.length() > 0) {
            if (!photos.isEmpty() && !rule.canTakeMore(photos.size())) {
                deletePhoto(photos.remove(photos.size() - 1));
            }
            photos.add(file);
            changed.run();
        } else if (file.exists() && !file.delete()) {
            Log.w(TAG, "could not remove empty photo file");
        }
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

    /** Delete every photo taken so far. */
    void discardAll() {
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

    private void toast(String message) {
        Toast.makeText(atakContext, message, Toast.LENGTH_LONG).show();
    }
}
