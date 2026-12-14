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

    private final Map<String, String> files;
    private final byte[] zip;
    private final String sha1;

    private OverlayPack(Map<String, String> files) {
        this.files = files;
        this.zip = zip(files);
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
        files.put(core + "entity.vsh", OverlayShaders.entityVsh());
        files.put(core + "entity.fsh", OverlayShaders.entityFsh());
        files.put(core + "position_tex_color.vsh", OverlayShaders.positionTexColorVsh());
        files.put(core + "position_tex_color.fsh", OverlayShaders.positionTexColorFsh());
        return new OverlayPack(files);
    }

    /** Path to text of every file in the pack. */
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

    private static byte[] zip(Map<String, String> files) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, String> file : files.entrySet()) {
                ZipEntry entry = new ZipEntry(file.getKey());
                entry.setTime(315532800000L); // 1980-01-01: stable bytes, stable hash
                zip.putNextEntry(entry);
                zip.write(file.getValue().getBytes(StandardCharsets.UTF_8));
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
