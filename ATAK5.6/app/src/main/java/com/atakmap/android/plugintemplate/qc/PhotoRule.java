package com.atakmap.android.plugintemplate.qc;

import java.util.Locale;

/**
 * Whether a QuickCapture button wants a photo, read from the button's own project config
 * rather than assumed.
 *
 * <p>QuickCapture describes this per template in {@code cameraInfo}. Seen in project
 * files:</p>
 * <pre>
 * "cameraInfo": { "required": true }
 * "cameraInfo": { "mode": "Automatic", "capturePhoto": true, "imageSize": "medium", "maxMedia": 3 }
 * </pre>
 * <p>{@link #from} accepts those keys plus a plain {@code photoMode} string
 * ({@code none} / {@code optional} / {@code required}), and decides:</p>
 * <ul>
 *   <li>No {@code cameraInfo} and no {@code photoMode}: no photo step.</li>
 *   <li>{@code capturePhoto: false}, or a mode of none / disabled / off: no photo step.</li>
 *   <li>{@code required: true}, or a mode of required / automatic: a photo is required.
 *       "Automatic" means QuickCapture takes the photo itself; here the operator takes it
 *       with the device camera, so it's treated as required.</li>
 *   <li>Any other {@code cameraInfo}: the photo is optional.</li>
 * </ul>
 *
 * <p>Pure Java with no JSON or Android types, so it's unit-tested on the JVM.</p>
 */
public final class PhotoRule {

    public enum Mode { NONE, OPTIONAL, REQUIRED }

    /** What the capture flow does for one button, once the layer is known. */
    public enum Step {
        /** Submit straight away, no photo prompt. */
        NO_PHOTO,
        /** Offer the camera; the operator may submit without a photo. */
        OPTIONAL,
        /** Offer the camera; Submit stays disabled until a photo is taken. */
        REQUIRED,
        /** The button requires a photo but the layer can't store attachments. */
        REQUIRED_BUT_LAYER_HAS_NO_ATTACHMENTS
    }

    /** Upper bound on photos per capture, whatever the project asks for. */
    public static final int MAX_PHOTOS_CAP = 10;

    public static final PhotoRule NONE = new PhotoRule(Mode.NONE, 0);

    public final Mode mode;
    /** Most photos the operator may attach (at least 1 unless the mode is NONE). */
    public final int maxPhotos;

    private PhotoRule(Mode mode, int maxPhotos) {
        this.mode = mode;
        this.maxPhotos = maxPhotos;
    }

    /**
     * Build the rule from the values found on one template.
     *
     * @param hasCameraInfo  the template has a {@code cameraInfo} object
     * @param required       {@code cameraInfo.required}, or null if absent
     * @param capturePhoto   {@code cameraInfo.capturePhoto}, or null if absent
     * @param cameraMode     {@code cameraInfo.mode}, or null if absent
     * @param maxMedia       {@code cameraInfo.maxMedia}, or null if absent
     * @param photoMode      a {@code photoMode} string on the template, or null if absent
     */
    public static PhotoRule from(boolean hasCameraInfo, Boolean required, Boolean capturePhoto,
                                 String cameraMode, Integer maxMedia, String photoMode) {
        Mode explicit = modeOf(photoMode);
        if (explicit == null) explicit = modeOf(cameraMode);

        Mode mode;
        if (!hasCameraInfo && photoMode == null) {
            mode = Mode.NONE;
        } else if (Boolean.FALSE.equals(capturePhoto)) {
            mode = Mode.NONE;
        } else if (Boolean.TRUE.equals(required)) {
            mode = Mode.REQUIRED;
        } else if (explicit != null) {
            mode = explicit;
        } else {
            mode = Mode.OPTIONAL;
        }
        if (mode == Mode.NONE) return NONE;

        int max = maxMedia == null || maxMedia < 1 ? 1 : Math.min(maxMedia, MAX_PHOTOS_CAP);
        return new PhotoRule(mode, max);
    }

    /** Map a QuickCapture mode string; null if it isn't one we recognise. */
    static Mode modeOf(String value) {
        if (value == null) return null;
        switch (value.trim().toLowerCase(Locale.US)) {
            case "none":
            case "disabled":
            case "off":
            case "never":
                return Mode.NONE;
            case "optional":
                return Mode.OPTIONAL;
            case "required":
            case "automatic":
            case "auto":
            case "always":
                return Mode.REQUIRED;
            default:
                return null;
        }
    }

    /** The step to run, given whether the target layer accepts attachments. */
    public Step stepFor(boolean layerAcceptsAttachments) {
        switch (mode) {
            case REQUIRED:
                return layerAcceptsAttachments
                        ? Step.REQUIRED : Step.REQUIRED_BUT_LAYER_HAS_NO_ATTACHMENTS;
            case OPTIONAL:
                return layerAcceptsAttachments ? Step.OPTIONAL : Step.NO_PHOTO;
            default:
                return Step.NO_PHOTO;
        }
    }

    /** Whether a capture holding {@code photoCount} photos may be submitted. */
    public boolean canSubmit(int photoCount) {
        return mode != Mode.REQUIRED || photoCount >= 1;
    }

    /** Whether the operator may take another photo. */
    public boolean canTakeMore(int photoCount) {
        return mode != Mode.NONE && photoCount < maxPhotos;
    }

    @Override public String toString() {
        return "PhotoRule{" + mode + ", max=" + maxPhotos + "}";
    }
}
