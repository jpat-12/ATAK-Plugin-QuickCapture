package com.atakmap.android.plugintemplate.util;

import static com.atakmap.android.plugintemplate.util.TokenHostPolicy.Decision.ASK;
import static com.atakmap.android.plugintemplate.util.TokenHostPolicy.Decision.ATTACH;
import static com.atakmap.android.plugintemplate.util.TokenHostPolicy.Decision.NEVER;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Plain-JVM tests; hosts are placeholders ({@code example.*} / {@code .invalid}). */
public class TokenHostPolicyTest {

    @Test
    public void arcGisOnlineOverHttpsGetsTheToken() {
        assertEquals(ATTACH, TokenHostPolicy.decide("https://www.arcgis.com/sharing/rest/content/items/abc"));
        assertEquals(ATTACH, TokenHostPolicy.decide("https://services1.arcgis.com/x/arcgis/rest/services/L/FeatureServer/0/addFeatures"));
        assertEquals(ATTACH, TokenHostPolicy.decide("https://myorg.maps.arcgis.com/sharing/rest"));
        assertEquals(ATTACH, TokenHostPolicy.decide("https://ARCGIS.COM/sharing"));
        assertEquals(ATTACH, TokenHostPolicy.decide("https://www.arcgis.com:443/sharing"));
    }

    @Test
    public void plainHttpNeverGetsTheToken() {
        assertEquals(NEVER, TokenHostPolicy.decide("http://www.arcgis.com/sharing/rest"));
        assertEquals(NEVER, TokenHostPolicy.decide("http://gis.example.org/server/rest/services/L/FeatureServer/0"));
    }

    @Test
    public void otherHttpsHostsRequireTheUser() {
        assertEquals(ASK, TokenHostPolicy.decide("https://gis.example.org/server/rest/services/L/FeatureServer/0"));
        assertEquals(ASK, TokenHostPolicy.decide("https://10.0.0.5/arcgis/rest/services"));
    }

    @Test
    public void lookalikeHostsAreNotArcGisOnline() {
        assertEquals(ASK, TokenHostPolicy.decide("https://arcgis.com.example.net/FeatureServer/0"));
        assertEquals(ASK, TokenHostPolicy.decide("https://evilarcgis.com/FeatureServer/0"));
        assertEquals(ASK, TokenHostPolicy.decide("https://www.arcgis.co/FeatureServer/0"));
        assertEquals(ASK, TokenHostPolicy.decide("https://arcgis.com.invalid/FeatureServer/0"));
    }

    @Test
    public void userInfoTricksAreRefused() {
        assertEquals(NEVER, TokenHostPolicy.decide("https://www.arcgis.com@example.net/FeatureServer/0"));
        assertEquals(NEVER, TokenHostPolicy.decide("https://user:pw@www.arcgis.com/sharing"));
    }

    @Test
    public void junkIsRefused() {
        assertEquals(NEVER, TokenHostPolicy.decide(null));
        assertEquals(NEVER, TokenHostPolicy.decide(""));
        assertEquals(NEVER, TokenHostPolicy.decide("not a url"));
        assertEquals(NEVER, TokenHostPolicy.decide("https:///nohost"));
        assertEquals(NEVER, TokenHostPolicy.decide("arcgis-quickcapture://?itemID=abc"));
        assertEquals(NEVER, TokenHostPolicy.decide("ftp://www.arcgis.com/x"));
    }

    @Test
    public void hostOfIsLowerCased() {
        assertEquals("gis.example.org", TokenHostPolicy.hostOf("https://GIS.Example.org:6443/arcgis"));
        assertEquals("", TokenHostPolicy.hostOf("nonsense"));
    }
}
