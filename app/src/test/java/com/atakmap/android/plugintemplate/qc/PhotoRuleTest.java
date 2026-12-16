package com.atakmap.android.plugintemplate.qc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PhotoRuleTest {

    private static PhotoRule rule(boolean hasCamera, Boolean required, Boolean capture,
                                  String mode, Integer max, String photoMode) {
        return PhotoRule.from(hasCamera, required, capture, mode, max, photoMode);
    }

    @Test
    public void noCameraInfoMeansNoPhotoStep() {
        assertSame(PhotoRule.NONE, rule(false, null, null, null, null, null));
        assertEquals(PhotoRule.Step.NO_PHOTO, PhotoRule.NONE.stepFor(true));
    }

    @Test
    public void requiredFlagMakesPhotoRequired() {
        PhotoRule r = rule(true, true, null, null, null, null);
        assertEquals(PhotoRule.Mode.REQUIRED, r.mode);
        assertEquals(1, r.maxPhotos);
    }

    @Test
    public void bareCameraInfoIsOptional() {
        assertEquals(PhotoRule.Mode.OPTIONAL, rule(true, null, null, null, null, null).mode);
        assertEquals(PhotoRule.Mode.OPTIONAL, rule(true, false, true, null, null, null).mode);
    }

    @Test
    public void capturePhotoFalseTurnsTheStepOff() {
        assertSame(PhotoRule.NONE, rule(true, true, false, "Automatic", 3, null));
    }

    @Test
    public void automaticModeIsRequiredAndKeepsMaxMedia() {
        PhotoRule r = rule(true, null, true, "Automatic", 3, null);
        assertEquals(PhotoRule.Mode.REQUIRED, r.mode);
        assertEquals(3, r.maxPhotos);
    }

    @Test
    public void photoModeStringsAreRead() {
        assertEquals(PhotoRule.Mode.OPTIONAL, rule(false, null, null, null, null, "Optional").mode);
        assertEquals(PhotoRule.Mode.REQUIRED, rule(false, null, null, null, null, "required").mode);
        assertSame(PhotoRule.NONE, rule(false, null, null, null, null, "none"));
        assertSame(PhotoRule.NONE, rule(true, null, null, "disabled", null, null));
    }

    @Test
    public void unknownModeStringFallsBackToOptional() {
        assertEquals(PhotoRule.Mode.OPTIONAL, rule(true, null, null, "Something", null, null).mode);
    }

    @Test
    public void maxPhotosIsClamped() {
        assertEquals(1, rule(true, null, null, null, 0, null).maxPhotos);
        assertEquals(1, rule(true, null, null, null, -4, null).maxPhotos);
        assertEquals(PhotoRule.MAX_PHOTOS_CAP, rule(true, null, null, null, 500, null).maxPhotos);
    }

    @Test
    public void stepDependsOnLayerAttachmentSupport() {
        PhotoRule optional = rule(true, null, null, null, null, null);
        PhotoRule required = rule(true, true, null, null, null, null);
        assertEquals(PhotoRule.Step.OPTIONAL, optional.stepFor(true));
        assertEquals(PhotoRule.Step.NO_PHOTO, optional.stepFor(false));
        assertEquals(PhotoRule.Step.REQUIRED, required.stepFor(true));
        assertEquals(PhotoRule.Step.REQUIRED_BUT_LAYER_HAS_NO_ATTACHMENTS, required.stepFor(false));
    }

    @Test
    public void submitAndTakeMoreFollowTheRule() {
        PhotoRule required = rule(true, true, null, null, 2, null);
        assertFalse(required.canSubmit(0));
        assertTrue(required.canSubmit(1));
        assertTrue(required.canTakeMore(1));
        assertFalse(required.canTakeMore(2));

        PhotoRule optional = rule(true, null, null, null, null, null);
        assertTrue(optional.canSubmit(0));
        assertFalse(optional.canTakeMore(1));

        assertFalse(PhotoRule.NONE.canTakeMore(0));
    }
}
