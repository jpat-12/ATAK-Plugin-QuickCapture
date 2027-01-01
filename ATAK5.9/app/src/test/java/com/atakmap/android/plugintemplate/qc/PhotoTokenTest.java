package com.atakmap.android.plugintemplate.qc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.sun.net.httpserver.HttpServer;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The photo steps must not hand the ArcGIS token to a server it may not go to. */
public class PhotoTokenTest {

    private static final String MADE_UP = "never-send-this";

    private final List<String> bodies = Collections.synchronizedList(new ArrayList<>());
    private HttpServer server;
    private String layer;

    @Before public void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            bodies.add(exchange.getRequestURI() + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
            byte[] answer = "{\"hasAttachments\":true,\"addAttachmentResult\":{\"success\":true}}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        server.start();
        // Plain http never gets the token (TokenHostPolicy), so this server must not see it.
        layer = "http://127.0.0.1:" + server.getAddress().getPort() + "/FeatureServer/0";
    }

    @After public void stop() {
        server.stop(0);
    }

    @Test public void photoSupportCheckKeepsTheToken() {
        assertEquals(Boolean.TRUE, new ArcGisQuickCaptureClient().attachmentSupport(layer, MADE_UP));
        assertEquals(1, bodies.size());
        assertFalse(bodies.get(0).contains(MADE_UP));
    }

    @Test public void photoUploadKeepsTheToken() throws Exception {
        File photo = File.createTempFile("qc-test", ".jpg");
        Files.write(photo.toPath(), new byte[]{1, 2, 3});
        try {
            new ArcGisQuickCaptureClient().addAttachment(layer, MADE_UP, 7, photo);
        } finally {
            assertTrue(photo.delete());
        }
        assertEquals(1, bodies.size());
        assertTrue(bodies.get(0).contains("/FeatureServer/0/7/addAttachment"));
        assertFalse(bodies.get(0).contains(MADE_UP));
    }
}
