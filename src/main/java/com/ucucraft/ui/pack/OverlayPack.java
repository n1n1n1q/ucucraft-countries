package com.ucucraft.ui.pack;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.ucucraft.ui.session.Overlay;

/**
 * The resource pack that turns menus into a screen overlay. Built in memory from the overlay's
 * settings; the same settings always give the same bytes, so the hash only changes when they do.
 */
public final class OverlayPack {

    /** Resource pack format of the 26.4 client the shaders were written against. */
    public static final int PACK_FORMAT = 104;

    /** Font of {@code Pixels} rows: a white square, a one-pixel back step and a blank cell. */
    public static final net.kyori.adventure.key.Key MAP_FONT = net.kyori.adventure.key.Key.key("countries", "map");
    public static final char MAP_SQUARE = '\uE100';
    public static final char MAP_BACK = '\uE101';
    public static final char MAP_BLANK = '\uE102';
    static final String SQUARE_TEXTURE = "assets/countries/textures/font/square.png";

    private final Map<String, String> files;
    private final Map<String, byte[]> binaries;
    private final byte[] zip;
    private final String sha1;

    private OverlayPack(Map<String, String> files, Map<String, byte[]> binaries) {
        this.files = files;
        this.binaries = binaries;
        this.zip = zip(files, binaries);
        this.sha1 = sha1(zip);
    }

    public static OverlayPack build(Overlay overlay) {
        Map<String, String> files = new LinkedHashMap<>();
        files.put("pack.mcmeta", """
                {
                  "pack": {
                    "description": "UCUCraft Countries: menus as a screen overlay",
                    "pack_format": %d,
                    "min_format": %d,
                    "max_format": %d
                  }
                }
                """.formatted(PACK_FORMAT, PACK_FORMAT, PACK_FORMAT));
        String core = "assets/minecraft/shaders/core/";
        files.put(core + "text.vsh", OverlayShaders.textVsh(overlay));
        files.put(core + "item.vsh", OverlayShaders.itemVsh(overlay));
        files.put(core + "item.fsh", OverlayShaders.itemFsh());
        files.put(core + "entity.vsh", OverlayShaders.entityVsh(overlay));
        files.put(core + "entity.fsh", OverlayShaders.entityFsh());
        files.put(core + "position_tex_color.vsh", OverlayShaders.positionTexColorVsh());
        files.put(core + "position_tex_color.fsh", OverlayShaders.positionTexColorFsh());
        files.put("assets/countries/font/map.json", """
                {
                  "providers": [
                    {"type": "bitmap", "file": "countries:font/square.png", "ascent": 7, "height": %d, "chars": ["\\u%04x"]},
                    {"type": "space", "advances": {"\\u%04x": -1, "\\u%04x": %d}}
                  ]
                }
                """.formatted(com.ucucraft.ui.session.EntityGeometry.PIXEL_GLYPH, (int) MAP_SQUARE, (int) MAP_BACK,
                (int) MAP_BLANK, com.ucucraft.ui.session.EntityGeometry.PIXEL_GLYPH));
        Map<String, byte[]> binaries = new LinkedHashMap<>();
        binaries.put(SQUARE_TEXTURE, whiteSquarePng(com.ucucraft.ui.session.EntityGeometry.PIXEL_GLYPH));
        return new OverlayPack(files, binaries);
    }

    /** A size-by-size opaque white PNG, written by hand so the bytes never vary. */
    static byte[] whiteSquarePng(int size) {
        try {
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            png.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
            java.nio.ByteBuffer header = java.nio.ByteBuffer.allocate(13);
            header.putInt(size).putInt(size).put((byte) 8).put((byte) 6).put((byte) 0).put((byte) 0).put((byte) 0);
            chunk(png, "IHDR", header.array());
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            for (int y = 0; y < size; y++) {
                raw.write(0);
                for (int x = 0; x < size * 4; x++) {
                    raw.write(0xFF);
                }
            }
            java.util.zip.Deflater deflater = new java.util.zip.Deflater(9);
            deflater.setInput(raw.toByteArray());
            deflater.finish();
            ByteArrayOutputStream packed = new ByteArrayOutputStream();
            byte[] buffer = new byte[256];
            while (!deflater.finished()) {
                packed.write(buffer, 0, deflater.deflate(buffer));
            }
            deflater.end();
            chunk(png, "IDAT", packed.toByteArray());
            chunk(png, "IEND", new byte[0]);
            return png.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void chunk(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
        byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        out.write(java.nio.ByteBuffer.allocate(4).putInt(data.length).array());
        out.write(name);
        out.write(data);
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(name);
        crc.update(data);
        out.write(java.nio.ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }

    /** Binary files of the pack (textures), by path. */
    public Map<String, byte[]> binaries() {
        return binaries;
    }

    /** Path to text of every text file in the pack. */
    public Map<String, String> files() {
        return files;
    }

    public byte[] zip() {
        return zip.clone();
    }

    int size() {
        return zip.length;
    }

    byte[] bytes() {
        return zip;
    }

    /** Lower-case hex SHA-1 of the zip, which the client checks after downloading. */
    public String sha1() {
        return sha1;
    }

    private static byte[] zip(Map<String, String> files, Map<String, byte[]> binaries) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Map<String, byte[]> all = new LinkedHashMap<>();
        files.forEach((path, text) -> all.put(path, text.getBytes(StandardCharsets.UTF_8)));
        all.putAll(binaries);
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, byte[]> file : all.entrySet()) {
                ZipEntry entry = new ZipEntry(file.getKey());
                entry.setTime(315532800000L); // 1980-01-01: stable bytes, stable hash
                zip.putNextEntry(entry);
                zip.write(file.getValue());
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private static String sha1(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
