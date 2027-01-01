package com.atakmap.android.plugintemplate.qc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** The photo steps must not hand the ArcGIS token to a server it may not go to. */
public class PhotoTokenTest {

    private static final String MADE_UP = "never-send-this";

    /** Each request as it arrived: request line, headers and body. */
    private final List<String> requests = Collections.synchronizedList(new ArrayList<>());
    // A plain socket: com.sun.net.httpserver is not there when Gradle compiles against Android.
    private ServerSocket server;
    private String layer;

    @Before public void start() throws Exception {
        server = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"));
        Thread answering = new Thread(this::answerUntilClosed, "made-up layer");
        answering.setDaemon(true);
        answering.start();
        // Plain http never gets the token (TokenHostPolicy), so this server must not see it.
        layer = "http://127.0.0.1:" + server.getLocalPort() + "/FeatureServer/0";
    }

    @After public void stop() throws Exception {
        server.close();
    }

    @Test public void photoSupportCheckKeepsTheToken() {
        assertEquals(Boolean.TRUE, new ArcGisQuickCaptureClient().attachmentSupport(layer, MADE_UP));
        assertEquals(1, requests.size());
        assertTrue(requests.get(0).endsWith("\r\n\r\nf=json"));
        assertFalse(requests.get(0).contains(MADE_UP));
    }

    @Test public void photoUploadKeepsTheToken() throws Exception {
        File photo = File.createTempFile("qc-test", ".jpg");
        Files.write(photo.toPath(), new byte[]{1, 2, 3});
        try {
            new ArcGisQuickCaptureClient().addAttachment(layer, MADE_UP, 7, photo);
        } finally {
            assertTrue(photo.delete());
        }
        assertEquals(1, requests.size());
        assertTrue(requests.get(0).startsWith("POST /FeatureServer/0/7/addAttachment "));
        assertTrue(requests.get(0).contains("\u0001\u0002\u0003"));
        assertFalse(requests.get(0).contains(MADE_UP));
    }

    private void answerUntilClosed() {
        while (!server.isClosed()) {
            try (Socket socket = server.accept()) {
                requests.add(readRequest(socket.getInputStream()));
                byte[] answer = "{\"hasAttachments\":true,\"addAttachmentResult\":{\"success\":true}}"
                        .getBytes(StandardCharsets.UTF_8);
                String head = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                        + answer.length + "\r\nConnection: close\r\n\r\n";
                socket.getOutputStream().write(head.getBytes(StandardCharsets.US_ASCII));
                socket.getOutputStream().write(answer);
                socket.getOutputStream().flush();
            } catch (IOException e) {
                // Closed by stop(), or the client hung up: the test's own checks then fail.
            }
        }
    }

    private static String readRequest(InputStream in) throws IOException {
        ByteArrayOutputStream read = new ByteArrayOutputStream();
        String head = "";
        while (!head.endsWith("\r\n\r\n")) {
            read.write(next(in));
            head = text(read);
        }
        int length = 0;
        for (String line : head.split("\r\n")) {
            if (line.toLowerCase(Locale.ROOT).startsWith("content-length:")) {
                length = Integer.parseInt(line.substring(line.indexOf(':') + 1).trim());
            }
        }
        for (int i = 0; i < length; i++) read.write(next(in));
        return text(read);
    }

    private static int next(InputStream in) throws IOException {
        int b = in.read();
        if (b < 0) throw new EOFException("request cut off");
        return b;
    }

    private static String text(ByteArrayOutputStream bytes) {
        return new String(bytes.toByteArray(), StandardCharsets.ISO_8859_1);
    }
}
