package com.ucucraft.ui.pack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.ucucraft.ui.session.Overlay;
import com.ucucraft.ui.session.UiConfig;
import com.ucucraft.ui.session.Viewport;

class OverlayPackTest {

    private static final Overlay OVERLAY = new Overlay(UiConfig.defaults().safe(), UiConfig.defaults().panelAspect(), 14);

    @Test
    void packHoldsTheShadersAndAStableHash() throws IOException {
        OverlayPack pack = OverlayPack.build(OVERLAY);
        Map<String, String> unzipped = new HashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(pack.zip()))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                byte[] bytes = in.readAllBytes();
                if (entry.getName().endsWith(".png")) {
                    assertTrue(java.util.Arrays.equals(pack.binaries().get(entry.getName()), bytes), entry.getName());
                    java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes));
                    assertEquals(8, image.getWidth(), "square glyph is readable and 8 pixels wide");
                    assertEquals(0xFFFFFFFF, image.getRGB(3, 5), "square glyph is opaque white");
                    continue;
                }
                unzipped.put(entry.getName(), new String(bytes, StandardCharsets.UTF_8));
            }
        }
        assertEquals(pack.files(), unzipped);
        assertTrue(unzipped.get("assets/countries/font/map.json").contains("\"file\": \"countries:font/square.png\""));
        assertTrue(unzipped.get("assets/countries/font/map.json").contains("\"\\ue101\": -1"));
        assertTrue(unzipped.get("pack.mcmeta").contains("\"min_format\": " + OverlayPack.PACK_FORMAT));
        assertEquals(pack.sha1(), OverlayPack.build(OVERLAY).sha1(), "same settings, same bytes");
        Overlay other = new Overlay(new Viewport.Ndc(-0.7, 0.7, -0.5, 0.6), OVERLAY.panelAspect(), 14);
        assertNotEquals(pack.sha1(), OverlayPack.build(other).sha1(), "the hash follows the settings");
        assertTrue(pack.sha1().matches("[0-9a-f]{40}"));
    }

    @Test
    void shadersCarryTheJavaConstants() {
        String text = OverlayShaders.textVsh(OVERLAY);
        assertTrue(text.contains("const float CU_PANEL = 100000.000000;"));
        assertTrue(text.contains("const float CU_CURSOR = 200000.000000;"));
        assertTrue(text.contains("const float CU_PLANE = " + String.format(java.util.Locale.ROOT, "%.6f", OVERLAY.planeDistance())));
        assertTrue(text.contains("vec4(-0.620000, 0.620000, -0.500000, 0.560000)"));
        assertTrue(OverlayShaders.positionTexColorVsh().contains("0.625000"), "flag fraction is 5/128 of a block");
    }

    // ---- compiling the shaders as the game would ----

    /** The 26.4 includes' interface: the uniform blocks and functions the shaders use, as declared there. */
    private static final Map<String, String> INCLUDES = Map.of(
            "dynamictransforms.glsl", """
                    layout(std140) uniform DynamicTransforms {
                        mat4 ModelViewMat;
                        mat4 TextureMat;
                        vec4 ColorModulator;
                        vec3 ModelOffset;
                    };
                    """,
            "projection.glsl", """
                    layout(std140) uniform Projection {
                        mat4 ProjMat;
                    };
                    """,
            "globals.glsl", """
                    layout(std140) uniform Globals {
                        ivec3 CameraBlockPos;
                        float GlintAlpha;
                        vec3 CameraOffset;
                        float GameTime;
                        vec2 ScreenSize;
                        int MenuBlurRadius;
                        int UseRgss;
                    };
                    """,
            "fog.glsl", """
                    layout(std140) uniform Fog {
                        vec4 FogColor;
                        float FogEnvironmentalStart;
                        float FogEnvironmentalEnd;
                        float FogRenderDistanceStart;
                        float FogRenderDistanceEnd;
                        float FogSkyEnd;
                        float FogCloudsEnd;
                    };
                    vec4 apply_fog(vec4 c, float s, float y, float es, float ee, float rs, float re, vec4 f) {
                        return vec4(mix(c.rgb, f.rgb, clamp((s - rs) / (re - rs), 0.0, 1.0) * f.a), c.a);
                    }
                    float fog_spherical_distance(vec3 pos) { return length(pos); }
                    float fog_cylindrical_distance(vec3 pos) { return max(length(pos.xz), abs(pos.y)); }
                    """,
            "sample_lightmap.glsl", """
                    vec4 sample_lightmap(sampler2D lightMap, ivec2 uv) {
                        return texture(lightMap, clamp((uv / 256.0) + 0.5 / 16.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0)));
                    }
                    """,
            "light.glsl", """
                    layout(std140) uniform Lighting {
                        vec3 Light0_Direction;
                        vec3 Light1_Direction;
                    };
                    vec2 minecraft_compute_light(vec3 lightDir0, vec3 lightDir1, vec3 normal) {
                        return vec2(dot(lightDir0, normal), dot(lightDir1, normal));
                    }
                    vec4 minecraft_mix_light_separate(vec2 light, vec4 color) {
                        return vec4(color.rgb * min(1.0, (max(light.x, 0.0) + max(light.y, 0.0)) * 0.6 + 0.4), color.a);
                    }
                    vec4 minecraft_mix_light(vec3 lightDir0, vec3 lightDir1, vec3 normal, vec4 color) {
                        return minecraft_mix_light_separate(minecraft_compute_light(lightDir0, lightDir1, normal), color);
                    }
                    """,
            "oit.glsl", """
                    vec4 sampleColorForAccumulation(vec4 color) { return color; }
                    void executeAlphaOnlyPhase(float deviceDepth, float alpha) {
                        if (alpha < 0.01) {
                            discard;
                        }
                    }
                    """);

    private static final Pattern INCLUDE = Pattern.compile("#include <minecraft:([a-z_]+\\.glsl)>");

    /**
     * The real includes, read from a 26.4 client jar when there is one (the launcher's, or the
     * one {@code -Dui.clientJar} names); null otherwise. Nothing of the game is kept in this repository.
     */
    private static Map<String, String> clientIncludes() throws IOException {
        String named = System.getProperty("ui.clientJar", "");
        File jar = named.isBlank()
                ? new File(System.getProperty("user.home"), "Library/Application Support/minecraft/versions/26.4/26.4.jar")
                : new File(named);
        if (!jar.isFile()) {
            jar = new File(System.getProperty("user.home"), ".minecraft/versions/26.4/26.4.jar");
        }
        if (!jar.isFile()) {
            return null;
        }
        Map<String, String> found = new HashMap<>();
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(jar)) {
            for (String name : INCLUDES.keySet()) {
                ZipEntry entry = zip.getEntry("assets/minecraft/shaders/include/" + name);
                if (entry == null) {
                    return null;
                }
                try (InputStream in = zip.getInputStream(entry)) {
                    found.put(name, new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
        }
        return found;
    }

    private static String inline(String source, Map<String, String> includes) {
        Matcher m = INCLUDE.matcher(source);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String body = includes.get(m.group(1));
            if (body == null) {
                throw new AssertionError("no stub for include " + m.group(1));
            }
            m.appendReplacement(out, Matcher.quoteReplacement(body));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String validator() {
        for (String dir : List.of("/opt/homebrew/bin", "/usr/local/bin", "/usr/bin")) {
            File f = new File(dir, "glslangValidator");
            if (f.canExecute()) {
                return f.getPath();
            }
        }
        return null;
    }

    private static void compile(Path dir, String name, String stage, String source, List<String> defines) throws Exception {
        compile(dir, name, stage, source, defines, INCLUDES, "stub");
        Map<String, String> real = clientIncludes();
        if (real != null) {
            compile(dir, name, stage, source, defines, real, "client");
        }
    }

    private static void compile(Path dir, String name, String stage, String source, List<String> defines,
                                Map<String, String> includes, String kind) throws Exception {
        String tool = validator();
        assumeTrue(tool != null, "glslangValidator is not installed; shaders not compiled");
        String suffix = defines.isEmpty() ? "plain" : String.join("_", defines).replace(' ', '-');
        Path file = dir.resolve(name + "-" + kind + "-" + suffix + "." + stage);
        StringBuilder defined = new StringBuilder();
        defines.forEach(d -> defined.append("#define ").append(d).append('\n'));
        String body = inline(source, includes);
        int afterExtension = body.indexOf('\n', body.indexOf("#extension")) + 1;
        Files.writeString(file, body.substring(0, afterExtension) + defined + body.substring(afterExtension));
        List<String> command = new ArrayList<>(List.of(tool, file.toString()));
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(p.waitFor(60, TimeUnit.SECONDS), "glslang did not finish");
        assertEquals(0, p.exitValue(), name + " " + defines + " does not compile with " + kind + " includes:\n" + output);
    }

    @Test
    void shadersCompileWithEveryVariantTheGameUses(@TempDir Path dir) throws Exception {
        String text = OverlayShaders.textVsh(OVERLAY);
        compile(dir, "text", "vert", text, List.of());
        compile(dir, "text", "vert", text, List.of("AFFECTED_BY_FOG_AND_LIGHT"));
        String item = OverlayShaders.itemVsh(OVERLAY);
        compile(dir, "item", "vert", item, List.of());
        compile(dir, "item", "vert", item, List.of("GLINT"));
        compile(dir, "item", "vert", item, List.of("GLINT", "GLINT_SPECIAL"));
        compile(dir, "item", "vert", item, List.of("OIT_ALPHA_ONLY"));
        String itemFsh = OverlayShaders.itemFsh();
        compile(dir, "item", "frag", itemFsh, List.of());
        compile(dir, "item", "frag", itemFsh, List.of("GLINT"));
        compile(dir, "item", "frag", itemFsh, List.of("ALPHA_CUTOUT 0.1"));
        compile(dir, "item", "frag", itemFsh, List.of("OIT_ALPHA_ONLY"));
        String entity = OverlayShaders.entityVsh(OVERLAY);
        String entityFsh = OverlayShaders.entityFsh();
        for (List<String> defines : List.of(List.<String>of(), List.of("PER_FACE_LIGHTING"), List.of("NO_CARDINAL_LIGHTING"),
                List.of("EMISSIVE"), List.of("NO_OVERLAY"), List.of("GLINT"), List.of("APPLY_TEXTURE_MATRIX"),
                List.of("OIT_ALPHA_ONLY"), List.of("ALPHA_CUTOUT 0.1", "DISSOLVE"),
                List.of("EMISSIVE", "NO_OVERLAY", "NO_CARDINAL_LIGHTING"))) {
            compile(dir, "entity", "vert", entity, defines);
            compile(dir, "entity", "frag", entityFsh, defines);
        }
        compile(dir, "position_tex_color", "vert", OverlayShaders.positionTexColorVsh(), List.of());
        compile(dir, "position_tex_color", "frag", OverlayShaders.positionTexColorFsh(), List.of());
    }

    @Test
    void hiddenPixelsAreDroppedByEveryHalfThatMarksThem() {
        assertTrue(OverlayShaders.entityVsh(OVERLAY).contains("layout(location = 8) out float cuHide;"));
        assertTrue(OverlayShaders.entityFsh().contains("layout(location = 8) in float cuHide;"));
        assertTrue(OverlayShaders.itemVsh(OVERLAY).contains("layout(location = 7) out float cuHide;"));
        assertTrue(OverlayShaders.itemFsh().contains("layout(location = 7) in float cuHide;"));
        for (String fsh : List.of(OverlayShaders.entityFsh(), OverlayShaders.itemFsh())) {
            assertTrue(fsh.contains("if (cuHide > 0.5) {\n        discard;"), "drops marked pixels first");
        }
        // The menu's own icons are never hidden, however close: they are placed on the screen.
        assertTrue(OverlayShaders.itemVsh(OVERLAY).contains("cuHide = !cu && cu_near(Position)"));
        assertTrue(OverlayShaders.entityVsh(OVERLAY).contains("cuHide = !cu && cu_near(Position)"));
        assertTrue(OverlayShaders.entityVsh(OVERLAY).contains("const float CU_HIDE_NEAR = 2.200000;"));
    }

    /**
     * Banners, heads and other items with a special model are drawn by the entity pipeline even
     * inside an item display, so entity.vsh must put the menu's vertices on the screen the same
     * way item.vsh does, or flags and faces stay out in the world.
     */
    @Test
    void specialModelItemsAreDrawnOnTheOverlayToo() {
        String entity = OverlayShaders.entityVsh(OVERLAY);
        String item = OverlayShaders.itemVsh(OVERLAY);
        String overlay = item.substring(item.indexOf("// ---- UCUCraft Countries menu overlay"),
                item.indexOf("// ---- end of overlay ----"));
        assertTrue(entity.contains(overlay), "entity.vsh carries the same overlay function as item.vsh");
        assertTrue(entity.contains("gl_Position = cu ? cuClip : ProjMat * ModelViewMat * vec4(Position, 1.0);"));
        assertTrue(entity.contains("sphericalVertexDistance = cu ? -1.0e6"), "the overlay is never fogged");
        assertTrue(entity.contains("lightMapColor = cu ? vec4(1.0)"), "nor darkened at night");
    }

    @Test
    void positionTexColorHalvesLink() {
        // The game links the two halves by location: every output the vertex half writes is read.
        String vsh = OverlayShaders.positionTexColorVsh();
        String fsh = OverlayShaders.positionTexColorFsh();
        Pattern out = Pattern.compile("layout\\(location = (\\d)\\) (?:flat )?out (\\w+) (\\w+);");
        Matcher m = out.matcher(vsh);
        int count = 0;
        while (m.find()) {
            count++;
            String in = "layout(location = " + m.group(1) + ") " + (vsh.substring(m.start(), m.end()).contains("flat") ? "flat " : "")
                    + "in " + m.group(2) + " " + m.group(3) + ";";
            assertTrue(fsh.contains(in), "fragment half lacks " + in);
        }
        assertEquals(5, count);
    }
}
