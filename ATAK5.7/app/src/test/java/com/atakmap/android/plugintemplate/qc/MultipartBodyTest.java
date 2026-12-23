package com.atakmap.android.plugintemplate.qc;

import static org.junit.Assert.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

public class MultipartBodyTest {

    @Test
    public void bodyHasFieldsThenFileThenClosingBoundary() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("f", "json");
        fields.put("token", "tkn");
        byte[] body = ArcGisQuickCaptureClient.multipartBody("BND", fields, "attachment",
                "qc_1.jpg", "image/jpeg", new byte[]{1, 2, 3});
        String expected = "--BND\r\n"
                + "Content-Disposition: form-data; name=\"f\"\r\n\r\njson\r\n"
                + "--BND\r\n"
                + "Content-Disposition: form-data; name=\"token\"\r\n\r\ntkn\r\n"
                + "--BND\r\n"
                + "Content-Disposition: form-data; name=\"attachment\"; filename=\"qc_1.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n"
                + "\u0001\u0002\u0003"
                + "\r\n--BND--\r\n";
        assertEquals(expected, new String(body, StandardCharsets.ISO_8859_1));
    }

    @Test
    public void quotesAreStrippedFromFileName() {
        byte[] body = ArcGisQuickCaptureClient.multipartBody("B", new LinkedHashMap<>(), "a",
                "x\"y.jpg", "image/jpeg", new byte[0]);
        String s = new String(body, StandardCharsets.ISO_8859_1);
        assertEquals(true, s.contains("filename=\"xy.jpg\""));
    }
}
