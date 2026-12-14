package com.ucucraft.ui.pack;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import org.junit.jupiter.api.Test;

import com.ucucraft.ui.session.Overlay;
import com.ucucraft.ui.session.UiConfig;

class PackServerTest {

    private static final OverlayPack PACK = OverlayPack.build(
            new Overlay(UiConfig.defaults().safe(), UiConfig.defaults().panelAspect(), 14));

    private static HttpResponse<byte[]> get(PackServer server, String method, String path) throws Exception {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + path))
                .method(method, HttpRequest.BodyPublishers.noBody()).timeout(Duration.ofSeconds(5)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    @Test
    void servesThePackAndNothingElse() throws Exception {
        try (PackServer server = new PackServer("127.0.0.1", 0, () -> PACK, Logger.getAnonymousLogger())) {
            HttpResponse<byte[]> ok = get(server, "GET", PackServer.PATH + "?v=" + PACK.sha1());
            assertEquals(200, ok.statusCode());
            assertArrayEquals(PACK.zip(), ok.body());
            assertEquals("application/zip", ok.headers().firstValue("content-type").orElse(""));
            HttpResponse<byte[]> head = get(server, "HEAD", PackServer.PATH);
            assertEquals(200, head.statusCode());
            assertEquals(String.valueOf(PACK.size()), head.headers().firstValue("content-length").orElse(""));
            assertEquals(404, get(server, "GET", "/etc/passwd").statusCode());
            assertEquals(405, get(server, "POST", PackServer.PATH).statusCode());
            assertEquals(1, server.served());
        }
    }

    @Test
    void silentConnectionsDoNotBlockDownloads() throws Exception {
        try (PackServer server = new PackServer("127.0.0.1", 0, () -> PACK, Logger.getAnonymousLogger())) {
            List<Socket> idle = new ArrayList<>();
            try {
                for (int i = 0; i < PackServer.WORKERS; i++) {
                    idle.add(new Socket("127.0.0.1", server.port()));
                }
                // Every worker is now held by a connection that says nothing; a download must still
                // finish once their time is up, well inside the client's own patience.
                long start = System.nanoTime();
                try (Socket s = new Socket("127.0.0.1", server.port())) {
                    s.setSoTimeout(30_000);
                    OutputStream out = s.getOutputStream();
                    out.write(("GET " + PackServer.PATH + " HTTP/1.1\r\nHost: x\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    out.flush();
                    InputStream in = s.getInputStream();
                    String status = new String(in.readNBytes(12), StandardCharsets.US_ASCII);
                    assertEquals("HTTP/1.1 200", status);
                }
                assertTrue(System.nanoTime() - start < 2L * PackServer.TIMEOUT_MS * 1_000_000, "download waited too long");
            } finally {
                for (Socket s : idle) {
                    s.close();
                }
            }
        }
    }

    @Test
    void anOversizedRequestIsRefused() throws Exception {
        try (PackServer server = new PackServer("127.0.0.1", 0, () -> PACK, Logger.getAnonymousLogger());
             Socket s = new Socket("127.0.0.1", server.port())) {
            s.setSoTimeout(10_000);
            OutputStream out = s.getOutputStream();
            out.write("GET /countries-ui.zip HTTP/1.1\r\nX: ".getBytes(StandardCharsets.US_ASCII));
            try {
                out.write("a".repeat(20_000).getBytes(StandardCharsets.US_ASCII));
                out.flush();
            } catch (IOException closedEarly) {
                return; // refused while still sending: also fine
            }
            String status = new String(s.getInputStream().readNBytes(12), StandardCharsets.US_ASCII);
            assertEquals("HTTP/1.1 400", status);
        }
    }
}
