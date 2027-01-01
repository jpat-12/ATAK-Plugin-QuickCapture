package com.atakmap.android.plugintemplate.qc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

/** Synthetic template JSON only; no real project data. */
public class TemplatePhotoParseTest {

    private static QuickCaptureProject.Template parse(String json) throws Exception {
        return QuickCaptureProject.Template.parse(new JSONObject(json));
    }

    @Test
    public void buttonWithoutCameraInfoTakesNoPhoto() throws Exception {
        QuickCaptureProject.Template t = parse("{\"templateId\":\"a\"}");
        assertEquals(PhotoRule.Mode.NONE, t.photoRule.mode);
        assertFalse(t.photoRequired);
    }

    @Test
    public void requiredCameraInfo() throws Exception {
        QuickCaptureProject.Template t = parse(
                "{\"templateId\":\"a\",\"cameraInfo\":{\"required\":true}}");
        assertEquals(PhotoRule.Mode.REQUIRED, t.photoRule.mode);
        assertTrue(t.photoRequired);
    }

    @Test
    public void automaticCameraInfoWithMaxMedia() throws Exception {
        QuickCaptureProject.Template t = parse("{\"templateId\":\"a\",\"cameraInfo\":"
                + "{\"mode\":\"Automatic\",\"capturePhoto\":true,\"imageSize\":\"medium\",\"maxMedia\":3}}");
        assertEquals(PhotoRule.Mode.REQUIRED, t.photoRule.mode);
        assertEquals(3, t.photoRule.maxPhotos);
    }

    @Test
    public void capturePhotoFalseAsString() throws Exception {
        QuickCaptureProject.Template t = parse(
                "{\"templateId\":\"a\",\"cameraInfo\":{\"capturePhoto\":\"false\"}}");
        assertEquals(PhotoRule.Mode.NONE, t.photoRule.mode);
    }

    @Test
    public void optionalCameraInfo() throws Exception {
        QuickCaptureProject.Template t = parse(
                "{\"templateId\":\"a\",\"cameraInfo\":{\"required\":false}}");
        assertEquals(PhotoRule.Mode.OPTIONAL, t.photoRule.mode);
        assertFalse(t.photoRequired);
    }

    @Test
    public void templateLevelPhotoMode() throws Exception {
        QuickCaptureProject.Template t = parse("{\"templateId\":\"a\",\"photoMode\":\"optional\"}");
        assertEquals(PhotoRule.Mode.OPTIONAL, t.photoRule.mode);
    }
}
