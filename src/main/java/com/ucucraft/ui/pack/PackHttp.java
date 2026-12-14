package com.ucucraft.ui.pack;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * The HTTP side of serving the overlay pack, shared by {@link PackServer} (its own port) and
 * {@link PackSniffer} (the game port): reads a request line, answers with the pack, 404, 405
 * or 400, and always closes the connection afterwards.
 */
public final class PackHttp {

    /** Longest request head accepted; real clients send a few hundred bytes. */
    public static final int MAX_HEAD = 8 * 1024;

    /** The bytes to send and whether they carry the pack itself (a GET of the pack's path). */
    public record Answer(byte[] bytes, boolean download) {
    }

    private PackHttp() {
    }

    /** The first line of a complete request head, without its line break. */
    static String requestLine(String head) {
        int end = head.indexOf("\r\n");
        return end < 0 ? head : head.substring(0, end);
    }

    /** The answer to a request line, or to a missing or oversized request when line is null. */
    public static Answer answer(String line, OverlayPack pack) {
        if (line == null) {
            return response(400, "Bad Request", null, false);
        }
        String[] parts = line.split(" ");
        if (parts.length < 2) {
            return response(400, "Bad Request", null, false);
        }
        boolean head = parts[0].equals("HEAD");
        if (!head && !parts[0].equals("GET")) {
            return response(405, "Method Not Allowed", null, false);
        }
        String path = parts[1];
        int query = path.indexOf('?');
        if (query >= 0) {
            path = path.substring(0, query);
        }
        if (!path.equals(PackServer.PATH)) {
            return response(404, "Not Found", null, false);
        }
        return response(200, "OK", pack, head);
    }

    private static Answer response(int code, String reason, OverlayPack pack, boolean headOnly) {
        byte[] body = pack == null ? reason.getBytes(StandardCharsets.US_ASCII) : pack.bytes();
        String type = pack == null ? "text/plain" : "application/zip";
        String headers = "HTTP/1.1 " + code + " " + reason + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + (pack == null ? "" : "ETag: \"" + pack.sha1() + "\"\r\n")
                + "Cache-Control: no-cache\r\n"
                + "Connection: close\r\n\r\n";
        ByteArrayOutputStream out = new ByteArrayOutputStream(headers.length() + (headOnly ? 0 : body.length));
        out.writeBytes(headers.getBytes(StandardCharsets.US_ASCII));
        if (!headOnly) {
            out.writeBytes(body);
        }
        return new Answer(out.toByteArray(), pack != null && !headOnly);
    }
}
