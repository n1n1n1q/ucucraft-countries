package com.ucucraft.ui.pack;

import java.util.Locale;

import com.ucucraft.ui.session.Overlay;

/**
 * The overlay pack's core shaders: the 26.4 client's own files with the overlay added. The game
 * links each pipeline from {@code core/<name>.vsh} and {@code .fsh}; only the vertex halves of
 * {@code text} and {@code item} change, so their fragment halves stay the game's own.
 *
 * <ul>
 *   <li>{@code text.vsh} draws every text display, background and glyphs alike (26.4 has no
 *       separate background shader). Overlay vertices are placed on the screen and skip the
 *       lightmap and fog.</li>
 *   <li>{@code item.vsh} draws item displays: menu icons.</li>
 *   <li>{@code entity.vsh} draws items with a special model (banners, heads, shields, chests,
 *       beds), which go through the entity pipeline even inside an item display. It places
 *       overlay vertices on the screen exactly as {@code item.vsh} does, or flags and heads
 *       would stay at the display entity's spot in the world.</li>
 *   <li>{@code entity} and {@code item} (both halves) also leave out whatever is drawn within
 *       {@link #HIDE_NEAR} blocks of the camera while a menu is open: the player's own arm,
 *       held item and, in third person, body, which would otherwise sway with every move of
 *       the cursor. They are cut per pixel, so a mob standing on the edge is cut cleanly.</li>
 *   <li>{@code position_tex_color} draws the HUD's sprites. While the camera carries the overlay
 *       flag it leaves out the crosshair and the hotbar, which would sit over the menu and
 *       confuse it with the cursor. The flag is a block fraction of the camera position no
 *       standing eye has: the seat is moved by at most 1/32 of a block to put it there.</li>
 * </ul>
 */
public final class OverlayShaders {

    /** The camera's block fraction is a multiple of 1/16 plus this on every axis while a menu is open. */
    public static final double FLAG_FRACTION = 5.0 / 128;
    private static final double FLAG_TOLERANCE = 0.002;
    /** Blocks from the camera within which entities and items are not drawn while a menu is open. */
    public static final double HIDE_NEAR = 2.2;

    private OverlayShaders() {
    }

    /** The eye position closest to v that carries the flag on this axis. */
    public static double flagged(double v) {
        double base = Math.floor(v * 16) / 16 + FLAG_FRACTION;
        double best = base;
        for (double c : new double[]{base - 1.0 / 16, base + 1.0 / 16}) {
            if (Math.abs(c - v) < Math.abs(best - v)) {
                best = c;
            }
        }
        return best;
    }

    /** What the shader's flag test says about one coordinate. */
    public static boolean isFlagged(double v) {
        double f = v - Math.floor(v);
        double x = (f * 16) - Math.floor(f * 16);
        return Math.abs(x - FLAG_FRACTION * 16) < FLAG_TOLERANCE;
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.6f", v);
    }

    /**
     * cu_menu() and cu_near(pos): whether the camera carries the menu flag, and whether a world
     * vertex is that close to it. Needs ProjMat, ModelViewMat and CameraOffset (globals).
     */
    static String nearFunction() {
        return """

                // ---- UCUCraft Countries: hide the player's own model behind an open menu ----
                const float CU_HIDE_NEAR = @NEAR@;

                float cu_flag(float v) {
                    float f = fract(v);
                    return abs(fract(f * 16.0) - @FRACTION@) < @TOLERANCE@ ? 1.0 : 0.0;
                }

                bool cu_menu() {
                    vec3 cam = -CameraOffset;
                    return cu_flag(cam.x) * cu_flag(cam.y) * cu_flag(cam.z) > 0.5;
                }

                // A perspective (world or hand) draw this close to the camera while a menu is open.
                bool cu_near(vec3 pos) {
                    return ProjMat[3][3] == 0.0 && length((ModelViewMat * vec4(pos, 1.0)).xyz) < CU_HIDE_NEAR && cu_menu();
                }
                """
                .replace("@NEAR@", f(HIDE_NEAR))
                .replace("@FRACTION@", f(FLAG_FRACTION * 16))
                .replace("@TOLERANCE@", f(FLAG_TOLERANCE));
    }

    /** The overlay function both vertex shaders share; needs ProjMat and ModelViewMat. */
    static String overlayFunction(Overlay o) {
        return """

                // ---- UCUCraft Countries menu overlay (com.ucucraft.ui.session.Overlay) ----
                const float CU_PANEL = @PANEL@;
                const float CU_CURSOR = @CURSOR@;
                const float CU_SPAN = @SPAN@;
                const float CU_HALF = @HALF@;
                const float CU_STEP = @STEP@;
                const vec4 CU_SAFE = vec4(@LEFT@, @RIGHT@, @BOTTOM@, @TOP@);
                const float CU_ASPECT = @ASPECT@;
                const float CU_PLANE = @PLANE@;
                const float CU_DEPTH = @DEPTH@;
                const float CU_DEPTH_PER_UNIT = @DPU@;
                const float CU_DEPTH_CLAMP = @DCLAMP@;
                const float CU_CURSOR_DEPTH = @CDEPTH@;
                const float CU_MIN_FACING = @FACING@;
                const float CU_EDGE = @EDGE@;

                float cu_depth(float towardViewer) {
                    float k = clamp(towardViewer, -CU_DEPTH_CLAMP, CU_DEPTH_CLAMP) * CU_DEPTH_PER_UNIT;
                    // Reversed depth (near 1, far 0) has ProjMat[2][2] near 0, the classic one near -1.
                    return ProjMat[2][2] > -0.5 ? CU_DEPTH + k : -CU_DEPTH - k;
                }

                // True for the menu's vertices, with the clip position to draw them at.
                bool cu_overlay(vec3 p, out vec4 clip) {
                    clip = vec4(0.0);
                    if (ProjMat[3][3] != 0.0) {
                        return false; // orthographic: the GUI, never the overlay
                    }
                    float a = abs(ProjMat[1][1] / ProjMat[0][0]);
                    float h = min((CU_SAFE.w - CU_SAFE.z) * 0.5, (CU_SAFE.y - CU_SAFE.x) * 0.5 * a / CU_ASPECT);
                    vec2 c = vec2((CU_SAFE.x + CU_SAFE.y) * 0.5, (CU_SAFE.z + CU_SAFE.w) * 0.5);
                    vec3 q = p - vec3(0.0, CU_PANEL, 0.0);
                    if (abs(q.x) < CU_SPAN && abs(q.y) < CU_SPAN && abs(q.z) < CU_SPAN) {
                        clip = vec4(c.x + q.x / CU_HALF * h / a, c.y + q.y / CU_HALF * h, cu_depth(q.z), 1.0);
                        return true;
                    }
                    q = p - vec3(0.0, CU_CURSOR, 0.0);
                    if (abs(q.y) < CU_SPAN) {
                        float yawT = floor(q.x / CU_STEP + 0.5);
                        float pitchT = floor(q.z / CU_STEP + 0.5);
                        vec2 o = vec2(q.x - yawT * CU_STEP, q.z - pitchT * CU_STEP);
                        float yaw = radians(yawT * 0.1);
                        float pitch = radians(pitchT * 0.1);
                        vec3 fwd = vec3(-sin(yaw) * cos(pitch), -sin(pitch), cos(yaw) * cos(pitch));
                        vec3 right = vec3(-cos(yaw), 0.0, -sin(yaw));
                        vec3 up = vec3(-sin(yaw) * sin(pitch), cos(pitch), cos(yaw) * sin(pitch));
                        // The view matrix's third row is the camera's back axis in world space.
                        vec3 look = normalize(-vec3(ModelViewMat[0][2], ModelViewMat[1][2], ModelViewMat[2][2]));
                        float facing = dot(look, fwd);
                        if (facing < CU_MIN_FACING) {
                            clip = vec4(2.0, 2.0, 2.0, 1.0);
                            return true;
                        }
                        vec3 hit = look * (CU_PLANE / facing);
                        vec2 s = vec2(c.x + dot(hit, right) * h / a, c.y + dot(hit, up) * h);
                        s = clamp(s, vec2(-CU_EDGE), vec2(CU_EDGE));
                        clip = vec4(s.x + o.x / CU_HALF * h / a, s.y + q.y / CU_HALF * h,
                                cu_depth(CU_CURSOR_DEPTH + o.y), 1.0);
                        return true;
                    }
                    return false;
                }
                // ---- end of overlay ----
                """
                .replace("@PANEL@", f(Overlay.PANEL_BAND))
                .replace("@CURSOR@", f(Overlay.CURSOR_BAND))
                .replace("@SPAN@", f(Overlay.SPAN))
                .replace("@HALF@", f(Overlay.HALF))
                .replace("@STEP@", f(Overlay.STEP))
                .replace("@LEFT@", f(o.safe().left()))
                .replace("@RIGHT@", f(o.safe().right()))
                .replace("@BOTTOM@", f(o.safe().bottom()))
                .replace("@TOP@", f(o.safe().top()))
                .replace("@ASPECT@", f(o.panelAspect()))
                .replace("@PLANE@", f(o.planeDistance()))
                .replace("@DEPTH@", f(Overlay.DEPTH))
                .replace("@DPU@", String.format(Locale.ROOT, "%.8f", Overlay.DEPTH_PER_UNIT))
                .replace("@DCLAMP@", f(Overlay.DEPTH_CLAMP))
                .replace("@CDEPTH@", f(Overlay.CURSOR_DEPTH))
                .replace("@FACING@", f(Overlay.MIN_FACING))
                .replace("@EDGE@", f(Overlay.CURSOR_EDGE));
    }

    public static String textVsh(Overlay o) {
        return """
                #version 330
                #extension GL_ARB_separate_shader_objects : require

                #ifdef AFFECTED_BY_FOG_AND_LIGHT
                #include <minecraft:fog.glsl>
                #include <minecraft:sample_lightmap.glsl>
                #endif

                #include <minecraft:dynamictransforms.glsl>
                #include <minecraft:projection.glsl>

                layout(location = 0) in vec3 Position;
                layout(location = 1) in vec4 Color;
                layout(location = 2) in vec2 UV0;
                #ifdef AFFECTED_BY_FOG_AND_LIGHT
                layout(location = 3) in ivec2 UV2;
                #endif

                #ifdef AFFECTED_BY_FOG_AND_LIGHT
                uniform sampler2D Sampler2;
                layout(location = 0) out float sphericalVertexDistance;
                layout(location = 1) out float cylindricalVertexDistance;
                #endif

                layout(location = 2) out vec4 vertexColor;
                layout(location = 3) out vec2 texCoord0;
                """ + overlayFunction(o) + """

                void main() {
                    vec4 cuClip;
                    bool cu = cu_overlay(Position, cuClip);
                    gl_Position = cu ? cuClip : ProjMat * ModelViewMat * vec4(Position, 1.0);

                #ifdef AFFECTED_BY_FOG_AND_LIGHT
                    // Far below any fog start: the overlay is never fogged.
                    sphericalVertexDistance = cu ? -1.0e6 : fog_spherical_distance(Position);
                    cylindricalVertexDistance = cu ? -1.0e6 : fog_cylindrical_distance(Position);
                    vertexColor = cu ? Color : Color * sample_lightmap(Sampler2, UV2);
                #else
                    vertexColor = Color;
                #endif
                    texCoord0 = UV0;
                }
                """;
    }

    public static String itemVsh(Overlay o) {
        return """
                #version 330
                #extension GL_ARB_separate_shader_objects : require

                #include <minecraft:light.glsl>
                #include <minecraft:fog.glsl>
                #include <minecraft:dynamictransforms.glsl>
                #include <minecraft:projection.glsl>
                #include <minecraft:sample_lightmap.glsl>
                #include <minecraft:globals.glsl>

                layout(location = 0) in vec3 Position;
                layout(location = 1) in vec4 Color;
                layout(location = 2) in vec2 UV0;
                layout(location = 3) in ivec2 UV1;
                layout(location = 4) in ivec2 UV2;
                #ifdef GLINT_SPECIAL
                layout(location = 5) in vec2 UV3;
                #endif
                layout(location = 6) in vec3 Normal;

                #ifndef OIT_ALPHA_ONLY
                uniform sampler2D Sampler1;
                uniform sampler2D Sampler2;

                layout(location = 0) out float sphericalVertexDistance;
                layout(location = 1) out float cylindricalVertexDistance;
                #endif
                layout(location = 2) out vec4 vertexColor;
                #ifndef OIT_ALPHA_ONLY
                layout(location = 3) out vec4 lightMapColor;
                layout(location = 4) out vec4 overlayColor;
                #endif

                layout(location = 5) out vec2 texCoord0;
                #ifdef GLINT
                layout(location = 6) out vec2 texCoordGlint;
                #endif
                layout(location = 7) out float cuHide;
                """ + overlayFunction(o) + nearFunction() + """

                void main() {
                    vec4 cuClip;
                    bool cu = cu_overlay(Position, cuClip);
                    gl_Position = cu ? cuClip : ProjMat * ModelViewMat * vec4(Position, 1.0);
                    cuHide = !cu && cu_near(Position) ? 1.0 : 0.0;

                    #ifndef OIT_ALPHA_ONLY
                    sphericalVertexDistance = cu ? -1.0e6 : fog_spherical_distance(Position);
                    cylindricalVertexDistance = cu ? -1.0e6 : fog_cylindrical_distance(Position);
                    #endif
                    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, Color);
                    #ifndef OIT_ALPHA_ONLY
                    lightMapColor = cu ? vec4(1.0) : sample_lightmap(Sampler2, UV2);
                    overlayColor = texelFetch(Sampler1, UV1, 0);
                    #endif

                    texCoord0 = UV0;
                    #ifdef GLINT
                    #ifdef GLINT_SPECIAL
                    texCoordGlint = (TextureMat * vec4(UV3, 0.0, 1.0)).xy;
                    #else
                    texCoordGlint = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
                    #endif
                    #endif
                }
                """;
    }

    /**
     * The game's entity.vsh (every entity model, the first-person arm too, and items with a
     * special model such as banners and heads): overlay vertices go on the screen, and what is
     * near an open menu's camera is hidden.
     */
    public static String entityVsh(Overlay o) {
        return """
                #version 330
                #extension GL_ARB_separate_shader_objects : require

                #if defined(PER_FACE_LIGHTING) || !defined(NO_CARDINAL_LIGHTING)
                #include <minecraft:light.glsl>
                #endif
                #include <minecraft:fog.glsl>
                #include <minecraft:dynamictransforms.glsl>
                #include <minecraft:projection.glsl>
                #include <minecraft:sample_lightmap.glsl>
                #include <minecraft:globals.glsl>

                layout(location = 0) in vec3 Position;
                layout(location = 1) in vec4 Color;
                layout(location = 2) in vec2 UV0;
                layout(location = 3) in ivec2 UV1;
                layout(location = 4) in ivec2 UV2;
                layout(location = 5) in vec3 Normal;

                #if !defined(NO_OVERLAY) && !defined(OIT_ALPHA_ONLY)
                uniform sampler2D Sampler1;
                #endif

                #if !defined(EMISSIVE) && !defined(OIT_ALPHA_ONLY)
                uniform sampler2D Sampler2;
                #endif

                layout(location = 0) out float sphericalVertexDistance;
                layout(location = 1) out float cylindricalVertexDistance;

                #ifdef PER_FACE_LIGHTING
                layout(location = 2) out vec4 vertexPerFaceColorBack;
                layout(location = 3) out vec4 vertexPerFaceColorFront;
                #else
                layout(location = 2) out vec4 vertexColor;
                #endif

                #ifndef EMISSIVE
                layout(location = 4) out vec4 lightMapColor;
                #endif

                #ifndef NO_OVERLAY
                layout(location = 5) out vec4 overlayColor;
                #endif

                layout(location = 6) out vec2 texCoord0;
                #ifdef GLINT
                layout(location = 7) out vec2 texCoordGlint;
                #endif
                layout(location = 8) out float cuHide;
                """ + overlayFunction(o) + nearFunction() + """
                void main() {
                    vec4 cuClip;
                    bool cu = cu_overlay(Position, cuClip);
                    gl_Position = cu ? cuClip : ProjMat * ModelViewMat * vec4(Position, 1.0);
                    cuHide = !cu && cu_near(Position) ? 1.0 : 0.0;

                    sphericalVertexDistance = cu ? -1.0e6 : fog_spherical_distance(Position);
                    cylindricalVertexDistance = cu ? -1.0e6 : fog_cylindrical_distance(Position);

                #ifdef PER_FACE_LIGHTING
                    vec2 light = minecraft_compute_light(Light0_Direction, Light1_Direction, Normal);
                    vertexPerFaceColorBack = minecraft_mix_light_separate(-light, Color);
                    vertexPerFaceColorFront = minecraft_mix_light_separate(light, Color);
                #elif defined(NO_CARDINAL_LIGHTING)
                    vertexColor = Color;
                #else
                    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, Color);
                #endif

                #if !defined(EMISSIVE) && !defined(OIT_ALPHA_ONLY)
                    lightMapColor = cu ? vec4(1.0) : sample_lightmap(Sampler2, UV2);
                #endif

                #if !defined(NO_OVERLAY) && !defined(OIT_ALPHA_ONLY)
                    overlayColor = texelFetch(Sampler1, UV1, 0);
                #endif

                    texCoord0 = UV0;

                #ifdef APPLY_TEXTURE_MATRIX
                    texCoord0 = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
                #endif

                #ifdef GLINT
                    texCoordGlint = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
                #endif
                }
                """;
    }

    /** The game's entity.fsh, dropping the pixels entityVsh marked hidden. */
    public static String entityFsh() {
        return """
                #version 330
                #extension GL_ARB_separate_shader_objects : require

                #ifdef GLINT
                #include <minecraft:globals.glsl>
                #endif
                #include <minecraft:fog.glsl>
                #include <minecraft:dynamictransforms.glsl>
                #include <minecraft:oit.glsl>

                uniform sampler2D Sampler0;

                #ifdef DISSOLVE
                uniform sampler2D DissolveMaskSampler;
                #endif

                #ifdef GLINT
                uniform sampler2D GlintSampler;
                #endif

                layout(location = 0) in float sphericalVertexDistance;
                layout(location = 1) in float cylindricalVertexDistance;
                #ifdef PER_FACE_LIGHTING
                layout(location = 2) in vec4 vertexPerFaceColorBack;
                layout(location = 3) in vec4 vertexPerFaceColorFront;
                #else
                layout(location = 2) in vec4 vertexColor;
                #endif

                #ifndef EMISSIVE
                layout(location = 4) in vec4 lightMapColor;
                #endif

                #ifndef NO_OVERLAY
                layout(location = 5) in vec4 overlayColor;
                #endif

                layout(location = 6) in vec2 texCoord0;
                #ifdef GLINT
                layout(location = 7) in vec2 texCoordGlint;
                #endif
                layout(location = 8) in float cuHide;

                #ifndef OIT_ALPHA_ONLY
                layout(location = 0) out vec4 fragColor;
                #endif

                vec4 calculateFinalColor(vec4 color) {
                    #ifndef NO_OVERLAY
                    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
                    #endif

                    #ifndef EMISSIVE
                    color *= lightMapColor;
                    #endif

                    #ifdef GLINT
                    vec4 glintColor = GlintAlpha * texture(GlintSampler, texCoordGlint);
                    // Matches BlendFuntion.GLINT
                    color.rgb += glintColor.rgb * glintColor.rgb;
                    #endif

                    color = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);

                    #ifdef OIT_ACCUMULATE
                    color = sampleColorForAccumulation(color);
                    #endif

                    return color;
                }

                void main() {
                    if (cuHide > 0.5) {
                        discard;
                    }
                    vec4 color = texture(Sampler0, texCoord0);

                    #ifdef OIT_ADDITIVE
                    color.a = min(0.99, color.a);
                    #endif

                    #ifdef ALPHA_CUTOUT
                    if (color.a < ALPHA_CUTOUT) {
                        discard;
                    }
                    #endif

                    #ifdef PER_FACE_LIGHTING
                    vec4 faceVertexColor = gl_FrontFacing ? vertexPerFaceColorFront : vertexPerFaceColorBack;
                    #else
                    vec4 faceVertexColor = vertexColor;
                    #endif

                    #ifdef DISSOLVE
                    if (faceVertexColor.a < texture(DissolveMaskSampler, texCoord0).a) {
                        discard;
                    }
                    // The dissolve effect entirely replaces translucency
                    faceVertexColor.a = 1.0;
                    #endif

                    color *= faceVertexColor * ColorModulator;

                    #ifdef GLINT
                    color.a = max(color.a, GlintAlpha);
                    #endif

                    #ifdef OIT_ALPHA_ONLY
                    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
                    #else
                    fragColor = calculateFinalColor(color);
                    #endif
                }
                """;
    }

    /** The game's item.fsh, dropping the pixels itemVsh marked hidden. */
    public static String itemFsh() {
        return """
                #version 330
                #extension GL_ARB_separate_shader_objects : require

                #ifdef GLINT
                #include <minecraft:globals.glsl>
                #endif
                #include <minecraft:fog.glsl>
                #include <minecraft:dynamictransforms.glsl>
                #include <minecraft:oit.glsl>

                uniform sampler2D Sampler0;

                #ifdef GLINT
                uniform sampler2D GlintSampler;
                #endif

                #ifndef OIT_ALPHA_ONLY
                layout(location = 0) in float sphericalVertexDistance;
                layout(location = 1) in float cylindricalVertexDistance;
                #endif
                layout(location = 2) in vec4 vertexColor;
                #ifndef OIT_ALPHA_ONLY
                layout(location = 3) in vec4 lightMapColor;
                layout(location = 4) in vec4 overlayColor;
                #endif
                layout(location = 5) in vec2 texCoord0;
                #ifdef GLINT
                layout(location = 6) in vec2 texCoordGlint;
                #endif
                layout(location = 7) in float cuHide;

                #ifndef OIT_ALPHA_ONLY
                layout(location = 0) out vec4 fragColor;
                #endif

                #ifndef OIT_ALPHA_ONLY
                vec4 calculateFinalColor(vec4 color) {
                    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
                    color *= lightMapColor;

                    #ifdef GLINT
                    vec4 glintColor = GlintAlpha * texture(GlintSampler, texCoordGlint);// Glint color modulator?
                    // Matches BlendFuntion.GLINT
                    color.rgb += glintColor.rgb * glintColor.rgb;
                    #endif

                    color = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);

                    #ifdef OIT_ACCUMULATE
                    color = sampleColorForAccumulation(color);
                    #endif

                    return color;
                }
                #endif

                void main() {
                    if (cuHide > 0.5) {
                        discard;
                    }
                    vec4 color = texture(Sampler0, texCoord0);
                    #ifdef ALPHA_CUTOUT
                    if (color.a < ALPHA_CUTOUT) {
                        discard;
                    }
                    #endif

                    color *= vertexColor * ColorModulator;

                    #ifdef GLINT
                    color.a = max(color.a, GlintAlpha);
                    #endif

                    #ifdef OIT_ALPHA_ONLY
                    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
                    #else
                    fragColor = calculateFinalColor(color);
                    #endif
                }
                """;
    }

    public static String positionTexColorVsh() {
        return """
                #version 330
                #extension GL_ARB_separate_shader_objects : require

                #include <minecraft:dynamictransforms.glsl>
                #include <minecraft:projection.glsl>
                #include <minecraft:globals.glsl>

                layout(location = 0) in vec3 Position;
                layout(location = 1) in vec2 UV0;
                layout(location = 2) in vec4 Color;

                layout(location = 0) out vec2 texCoord0;
                layout(location = 1) out vec4 vertexColor;
                layout(location = 2) out vec2 cuGuiPos;
                layout(location = 3) flat out vec2 cuGuiSize;
                layout(location = 4) flat out float cuMenu;

                float cu_flag(float v) {
                    float f = fract(v);
                    return abs(fract(f * 16.0) - @FRACTION@) < @TOLERANCE@ ? 1.0 : 0.0;
                }

                void main() {
                    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

                    texCoord0 = UV0;
                    vertexColor = Color;
                    cuGuiPos = (ModelViewMat * vec4(Position, 1.0)).xy;
                    cuGuiSize = vec2(2.0 / abs(ProjMat[0][0]), 2.0 / abs(ProjMat[1][1]));
                    // Only GUI draws (orthographic) of a camera that carries the menu flag on all three axes.
                    vec3 cam = -CameraOffset;
                    cuMenu = ProjMat[3][3] == 1.0 ? cu_flag(cam.x) * cu_flag(cam.y) * cu_flag(cam.z) : 0.0;
                }
                """
                .replace("@FRACTION@", f(FLAG_FRACTION * 16))
                .replace("@TOLERANCE@", f(FLAG_TOLERANCE));
    }

    public static String positionTexColorFsh() {
        return """
                #version 330
                #extension GL_ARB_separate_shader_objects : require

                #include <minecraft:dynamictransforms.glsl>

                uniform sampler2D Sampler0;

                layout(location = 0) in vec2 texCoord0;
                layout(location = 1) in vec4 vertexColor;
                layout(location = 2) in vec2 cuGuiPos;
                layout(location = 3) flat in vec2 cuGuiSize;
                layout(location = 4) flat in float cuMenu;

                layout(location = 0) out vec4 fragColor;

                bool cu_in(vec2 p, vec2 a, vec2 b) {
                    return p.x >= a.x && p.x <= b.x && p.y >= a.y && p.y <= b.y;
                }

                void main() {
                    vec4 color = texture(Sampler0, texCoord0) * vertexColor;
                    if (color.a == 0.0) {
                        discard;
                    }
                    if (cuMenu > 0.5) {
                        vec2 mid = floor(cuGuiSize / 2.0);
                        // The crosshair: white, in the middle of the window.
                        if (cu_in(cuGuiPos, mid - 9.0, mid + 9.0) && all(greaterThan(color.rgb, vec3(0.99)))) {
                            discard;
                        }
                        // The hotbar row with its offhand slot, at the bottom; the rest of the HUD stays.
                        if (cu_in(cuGuiPos, vec2(mid.x - 122.0, cuGuiSize.y - 23.0), vec2(mid.x + 122.0, cuGuiSize.y))) {
                            discard;
                        }
                    }
                    fragColor = color * ColorModulator;
                }
                """;
    }
}
