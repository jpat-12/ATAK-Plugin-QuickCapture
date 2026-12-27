package com.atakmap.android.plugintemplate.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class LogRedactTest {

    @Test
    public void queryAndUserInfoAreDropped() {
        String out = LogRedact.url("https://user:pw@gis.example.org/rest/FeatureServer/0?token=SECRET&f=json");
        assertEquals("https://gis.example.org/rest/FeatureServer/0 [query redacted]", out);
        assertFalse(out.contains("SECRET"));
        assertFalse(out.contains("pw"));
    }

    @Test
    public void plainUrlKeepsPathAndPort() {
        assertEquals("https://gis.example.org:6443/arcgis", LogRedact.url("https://gis.example.org:6443/arcgis"));
    }

    @Test
    public void nonUrlTextIsReducedToItsLength() {
        assertEquals("<12 chars>", LogRedact.url("secret-value"));
        assertEquals("<20 chars>", LogRedact.url("arcgis-qc://?token=x"));
        assertEquals("null", LogRedact.url(null));
    }
}
