package legacyconnector.v1_7_10.org.lwjgl.opengl;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.FloatBuffer;
import org.kylepitcock.legacyconnector.v1_7_10.client.DisplayLists;
import org.kylepitcock.legacyconnector.v1_7_10.client.GlNotes;
import org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext;
import org.slf4j.LoggerFactory;

/**
 * Legacy {@code org.lwjgl.opengl.GL11}. Extends LWJGL 3's GL11, so every constant and every core-profile function
 * resolves to the real one; the fixed-function calls that no longer exist on Minecraft 1.21's core profile (matrix
 * stack, current color, lighting, alpha test, immediate mode) are re-implemented here on top of
 * {@link RenderContext} instead of crashing the game.
 */
public class GL11 extends GL11Guard {

    protected GL11() {
    }

    private static volatile java.util.Map<Integer, String> driverStrings = java.util.Map.of();

    public static void mcc$captureDriverStrings() {
        var values = new java.util.HashMap<Integer, String>();
        for (int key : new int[] {GL_VENDOR, GL_RENDERER, GL_VERSION, org.lwjgl.opengl.GL20.GL_SHADING_LANGUAGE_VERSION}) {
            String value = org.lwjgl.opengl.GL11.glGetString(key);
            if (value != null) values.put(key, value);
        }
        driverStrings = java.util.Map.copyOf(values);
    }

    public static String glGetString(int key) {
        return RenderSystem.isOnRenderThread() ? org.lwjgl.opengl.GL11.glGetString(key) : driverStrings.get(key);
    }

    // ------------------------------------------------------------------ texture queries

    private static final int GL_TEXTURE_BINDING_2D = 0x8069;
    private static final int GL_TEXTURE_WIDTH = 4096;
    private static final int GL_TEXTURE_HEIGHT = 4097;

    /**
     * Legacy bind calls only tell the render context which texture is current, so the real GL binding is unrelated to it: width and
     * height of "the bound texture" (mods compute UVs from them, Custom Main Menu's images) are read from the texture the legacy code bound.
     */
    public static int glGetTexLevelParameteri(int target, int level, int pname) {
        if (target == org.lwjgl.opengl.GL11.GL_TEXTURE_2D && (pname == GL_TEXTURE_WIDTH || pname == GL_TEXTURE_HEIGHT) && RenderSystem.isOnRenderThread()) {
            var rl = RenderContext.texture();
            if (rl != null) {
                try {
                    int id = net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(rl).getId();
                    int previous = org.lwjgl.opengl.GL11.glGetInteger(GL_TEXTURE_BINDING_2D);
                    GlStateManager._bindTexture(id);
                    int value = org.lwjgl.opengl.GL11.glGetTexLevelParameteri(target, level, pname);
                    GlStateManager._bindTexture(previous);
                    return value;
                } catch (RuntimeException | LinkageError e) {
                    // fall back to whatever is bound
                }
            }
        }
        return GL11Guard.glGetTexLevelParameteri(target, level, pname);
    }

    // ------------------------------------------------------------------ texture uploads (see GlPixels)

    public static void glTexImage2D(int target, int level, int internalFormat, int width, int height, int border, int format, int type, java.nio.ByteBuffer pixels) {
        GL11Guard.glTexImage2D(target, level, internalFormat, width, height, border, format, type, org.kylepitcock.legacyconnector.v1_7_10.client.GlPixels.safe(pixels, width, height, format, type));
    }

    public static void glTexImage2D(int target, int level, int internalFormat, int width, int height, int border, int format, int type, java.nio.IntBuffer pixels) {
        GL11Guard.glTexImage2D(target, level, internalFormat, width, height, border, format, type, org.kylepitcock.legacyconnector.v1_7_10.client.GlPixels.safe(pixels, width, height, format, type));
    }

    public static void glTexSubImage2D(int target, int level, int xOffset, int yOffset, int width, int height, int format, int type, java.nio.ByteBuffer pixels) {
        GL11Guard.glTexSubImage2D(target, level, xOffset, yOffset, width, height, format, type, org.kylepitcock.legacyconnector.v1_7_10.client.GlPixels.safe(pixels, width, height, format, type));
    }

    public static void glTexSubImage2D(int target, int level, int xOffset, int yOffset, int width, int height, int format, int type, java.nio.IntBuffer pixels) {
        GL11Guard.glTexSubImage2D(target, level, xOffset, yOffset, width, height, format, type, org.kylepitcock.legacyconnector.v1_7_10.client.GlPixels.safe(pixels, width, height, format, type));
    }

    // ------------------------------------------------------------------ LWJGL 2 overloads without the "v" suffix

    private static final int GL_MODELVIEW_MATRIX = 0x0BA6;
    private static final int GL_PROJECTION_MATRIX = 0x0BA7;
    private static final int GL_CURRENT_COLOR = 0x0B00;

    /** The matrix stack is emulated, so the current model-view and projection matrices come from the render context. */
    public static void glGetFloat(int pname, FloatBuffer params) {
        if (pname == GL_MODELVIEW_MATRIX) {
            if (RenderContext.pose() != null) RenderContext.readModelView(params);
            else if (RenderSystem.isOnRenderThread()) RenderSystem.getModelViewMatrix().get(params.position(), params);
        } else if (pname == GL_PROJECTION_MATRIX && RenderSystem.isOnRenderThread()) {
            RenderSystem.getProjectionMatrix().get(params.position(), params);
        } else if (pname == GL_CURRENT_COLOR) {
            RenderContext.currentColor(params);
        } else if (!legacyOnly(pname)) {
            GlNotes.realQuery("glGetFloat", pname);
            GL11Guard.glGetFloatv(pname, params);
        } else {
            GlNotes.zeroQuery("glGetFloat", pname);
        }
    }

    public static void glGetInteger(int pname, java.nio.IntBuffer params) {
        if (!legacyOnly(pname)) {
            GlNotes.realQuery("glGetInteger", pname);
            GL11Guard.glGetIntegerv(pname, params);
        } else {
            GlNotes.zeroQuery("glGetInteger", pname);
        }
    }

    public static void glGetBoolean(int pname, java.nio.ByteBuffer params) {
        if (!legacyOnly(pname)) {
            GlNotes.realQuery("glGetBoolean", pname);
            GL11Guard.glGetBooleanv(pname, params);
        } else {
            GlNotes.zeroQuery("glGetBoolean", pname);
        }
    }

    public static void glGetDouble(int pname, java.nio.DoubleBuffer params) {
        if (!legacyOnly(pname)) {
            GlNotes.realQuery("glGetDouble", pname);
            GL11Guard.glGetDoublev(pname, params);
        } else {
            GlNotes.zeroQuery("glGetDouble", pname);
        }
    }

    /**
     * State that exists only in the fixed-function pipeline (current colour, lists, lighting, fog, matrix mode and stacks, alpha test,
     * ...): querying it in a core profile raises GL_INVALID_ENUM, which the debug callback logged on every frame (#35).
     */
    private static boolean legacyOnly(int pname) {
        return (pname >= 0x0B00 && pname <= 0x0B0F) || (pname >= 0x0B30 && pname <= 0x0B33) || (pname >= 0x0B50 && pname <= 0x0B6F)
                || pname == 0x0BA0 || (pname >= 0x0BA3 && pname <= 0x0BA5) || pname == 0x0BA8 || pname == 0x0BB0
                || (pname >= 0x0BC0 && pname <= 0x0BC3) || (pname >= 0x0C30 && pname <= 0x0C31) || (pname >= 0x0C40 && pname <= 0x0C41);
    }

    public static float glGetFloat(int pname) {
        if (legacyOnly(pname)) {
            GlNotes.zeroQuery("glGetFloat", pname);
            return 0F;
        }
        GlNotes.realQuery("glGetFloat", pname);
        return GL11Guard.glGetFloat(pname);
    }

    public static int glGetInteger(int pname) {
        if (pname == 3041) return RenderContext.blendSrc(); // GL_BLEND_SRC
        if (pname == 3040) return RenderContext.blendDst(); // GL_BLEND_DST
        if (pname == GL_TEXTURE_BINDING_2D && RenderSystem.isOnRenderThread() && RenderContext.onDefaultTextureUnit()) {
            // legacy code saves the bound texture and binds it back after an overlay pass (eyes, glow layers); the binding it drew with is the
            // emulated one, which the real GL binding does not follow
            int id = RenderContext.currentTextureGlId();
            if (id != 0) return id;
        }
        if (legacyOnly(pname)) {
            GlNotes.zeroQuery("glGetInteger", pname);
            return 0;
        }
        GlNotes.realQuery("glGetInteger", pname);
        return GL11Guard.glGetInteger(pname);
    }

    public static double glGetDouble(int pname) {
        if (legacyOnly(pname)) {
            GlNotes.zeroQuery("glGetDouble", pname);
            return 0D;
        }
        GlNotes.realQuery("glGetDouble", pname);
        return GL11Guard.glGetDouble(pname);
    }

    public static boolean glGetBoolean(int pname) {
        // for a capability GL answers like glIsEnabled: emulated ones come from the tracked state (Fisk's Heroes tells its texture
        // pass from its hurt-overlay pass by GL_TEXTURE_2D, and drew suits as the overlay pass)
        switch (pname) {
            case 3553: case 2896: case 3008: case 2912: case 2977: case 32826: case 2903: case 3552: case 3168: case 3169: case 3170: case 3171:
                return glIsEnabled(pname);
            default:
                if (pname >= 0x4000 && pname <= 0x4007) return false;
                if (legacyOnly(pname)) {
                    GlNotes.zeroQuery("glGetBoolean", pname);
                    return false;
                }
                GlNotes.realQuery("glGetBoolean", pname);
                return GL11Guard.glGetBoolean(pname);
        }
    }

    /** Fixed-function capabilities (lighting, alpha test, fog, texturing, normalization...) are not GL capabilities any more: the tracked emulated state answers. */
    public static boolean glIsEnabled(int cap) {
        switch (cap) {
            case 3553: return org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.unitTexture2d();
            case 2896: case 3008: case 2912: case 2977: case 32826: case 2903: case 3552: case 3168: case 3169: case 3170: case 3171:
                return false;
            default:
                if (cap >= 0x4000 && cap <= 0x4007) return false; // GL_LIGHT0..7
                GlNotes.realQuery("glIsEnabled", cap);
                return GL11Guard.glIsEnabled(cap);
        }
    }

    public static void glTexParameter(int target, int pname, FloatBuffer params) {
        GL11Guard.glTexParameterfv(target, pname, params);
    }

    public static void glTexParameter(int target, int pname, java.nio.IntBuffer params) {
        GL11Guard.glTexParameteriv(target, pname, params);
    }

    public static void glTexGen(int coord, int pname, FloatBuffer params) {
        if (params == null || params.remaining() < 4) return;
        int p = params.position();
        org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.mcc$texGenPlane(coord, pname, params.get(p), params.get(p + 1), params.get(p + 2), params.get(p + 3));
    }

    public static void glTexEnv(int target, int pname, FloatBuffer params) {
        GlNotes.unemulated("glTexEnv");
    }

    public static void glTexEnv(int target, int pname, java.nio.IntBuffer params) {
        GlNotes.unemulated("glTexEnv");
    }

    public static void glLight(int light, int pname, FloatBuffer params) {
        GlNotes.unemulated("glLight");
    }

    public static void glMaterial(int face, int pname, FloatBuffer params) {
        GlNotes.unemulated("glMaterial");
    }

    public static void glFog(int pname, FloatBuffer params) {
        GlNotes.unemulated("glFog");
    }

    /** Fog start, end, density and mode: applied to the frame's fog when set by a legacy fog event handler (see LegacyFog). */
    public static void glFogf(int pname, float param) {
        org.kylepitcock.legacyconnector.v1_7_10.client.LegacyFog.fog(pname, param);
    }

    public static void glFogi(int pname, int param) {
        org.kylepitcock.legacyconnector.v1_7_10.client.LegacyFog.fog(pname, param);
    }

    public static void glLoadMatrix(FloatBuffer m) {
        if (m == null || m.remaining() < 16) return;
        org.joml.Matrix4f matrix = new org.joml.Matrix4f().set(m.position(), m);
        if (DisplayLists.recording() && DisplayLists.record(() -> RenderContext.loadModelViewMatrix(matrix))) return;
        RenderContext.loadModelViewMatrix(matrix);
    }

    public static void glLoadMatrix(java.nio.DoubleBuffer m) {
        if (m == null || m.remaining() < 16) return;
        org.joml.Matrix4f matrix = new org.joml.Matrix4f(new org.joml.Matrix4d().set(m.position(), m));
        if (DisplayLists.recording() && DisplayLists.record(() -> RenderContext.loadModelViewMatrix(matrix))) return;
        RenderContext.loadModelViewMatrix(matrix);
    }

    public static void glOrtho(double left, double right, double bottom, double top, double zNear, double zFar) {
        mcc$multMatrix(new org.joml.Matrix4f().setOrtho((float) left, (float) right, (float) bottom, (float) top, (float) zNear, (float) zFar));
    }

    public static void glFrustum(double left, double right, double bottom, double top, double zNear, double zFar) {
        mcc$multMatrix(new org.joml.Matrix4f().setFrustum((float) left, (float) right, (float) bottom, (float) top, (float) zNear, (float) zFar));
    }

    public static void glClipPlane(int plane, java.nio.DoubleBuffer equation) {
        GlNotes.unemulated("glClipPlane");
    }

    /** Copies the framebuffer into the texture the mod bound (bindings live in the render context, not in GL: see RenderContext.bindCurrentTextureToGl). */
    public static void glCopyTexSubImage2D(int target, int level, int xoffset, int yoffset, int x, int y, int width, int height) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glCopyTexSubImage2D(target, level, xoffset, yoffset, x, y, width, height))) return;
        if (!RenderSystem.isOnRenderThread()) return;
        if (target == org.lwjgl.opengl.GL11.GL_TEXTURE_2D) RenderContext.bindCurrentTextureToGl();
        GL11Guard.glCopyTexSubImage2D(target, level, xoffset, yoffset, x, y, width, height);
    }

    /**
     * Texture parameters (the filter of a panorama's blur texture) go to the texture the mod bound, not to whatever GL has bound.
     * The modern renderer resets a texture's filter to nearest whenever it draws with it (TextureStateShard), so a mod texture
     * remembers a linear magnification filter the legacy code asked for and keeps it through those resets.
     */
    public static void glTexParameteri(int target, int pname, int param) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glTexParameteri(target, pname, param))) return;
        if (!RenderSystem.isOnRenderThread()) return;
        if (target == org.lwjgl.opengl.GL11.GL_TEXTURE_2D) {
            var tex = RenderContext.bindCurrentTextureToGl();
            if (pname == org.lwjgl.opengl.GL11.GL_TEXTURE_MAG_FILTER && tex instanceof legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.DynamicTexture.Modern m) {
                m.mcc$linear = param == org.lwjgl.opengl.GL11.GL_LINEAR;
            }
        }
        GL11Guard.glTexParameteri(target, pname, param);
    }

    public static void glTexParameterf(int target, int pname, float param) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glTexParameterf(target, pname, param))) return;
        if (!RenderSystem.isOnRenderThread()) return;
        if (target == org.lwjgl.opengl.GL11.GL_TEXTURE_2D) RenderContext.bindCurrentTextureToGl();
        GL11Guard.glTexParameterf(target, pname, param);
    }

    public static void glCopyTexImage2D(int target, int level, int internalFormat, int x, int y, int width, int height, int border) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glCopyTexImage2D(target, level, internalFormat, x, y, width, height, border))) return;
        if (!RenderSystem.isOnRenderThread()) return;
        if (target == org.lwjgl.opengl.GL11.GL_TEXTURE_2D) RenderContext.bindCurrentTextureToGl();
        GL11Guard.glCopyTexImage2D(target, level, internalFormat, x, y, width, height, border);
    }

    /** Binds a GL texture the mod created itself, and makes the emulated renderer draw with it. */
    public static void glBindTexture(int target, int texture) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glBindTexture(target, texture))) return;
        if (!RenderSystem.isOnRenderThread()) return;
        if (target == org.lwjgl.opengl.GL11.GL_TEXTURE_2D) {
            // an animated tile that binds its sheet with raw GL (its id came from getTexture(path)): Animations147 learns the sheet from the path
            legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureManager.INSTANCE.mcc$noteBinding(texture);
            // a bind on another unit (the lightmap's) is not the texture legacy geometry draws with; the modern renderer binds
            // its own lightmap
            if (!RenderContext.onDefaultTextureUnit()) return;
            int tex =legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureManager.INSTANCE.mcc$resolve(texture);
            // an id RenderEngine.getTexture(path) returned for a texture the game had not loaded yet: bind it by its location
            var named = legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureManager.INSTANCE.mcc$handleLocation(tex);
            if (named != null) {
                legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureManager.INSTANCE.bindTexture(named);
                return;
            }
            GlStateManager._bindTexture(tex);
            if (tex != 0) RenderContext.bindTexture(org.kylepitcock.legacyconnector.v1_7_10.client.RawGlTextures.location(tex));
        } else {
            GL11Guard.glBindTexture(target, texture);
        }
    }

    // ------------------------------------------------------------------ matrix stack

    public static void glPushMatrix() {
        if (DisplayLists.recording() && DisplayLists.record(() -> glPushMatrix())) return;
        RenderContext.push();
    }

    public static void glPopMatrix() {
        if (DisplayLists.recording() && DisplayLists.record(() -> glPopMatrix())) return;
        RenderContext.pop();
    }

    public static void glTranslatef(float x, float y, float z) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glTranslatef(x, y, z))) return;
        RenderContext.translate(x, y, z);
    }

    public static void glTranslated(double x, double y, double z) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glTranslated(x, y, z))) return;
        RenderContext.translate(x, y, z);
    }

    public static void glRotatef(float angle, float x, float y, float z) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glRotatef(angle, x, y, z))) return;
        RenderContext.rotate(angle, x, y, z);
    }

    public static void glRotated(double angle, double x, double y, double z) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glRotated(angle, x, y, z))) return;
        RenderContext.rotate((float) angle, (float) x, (float) y, (float) z);
    }

    public static void glScalef(float x, float y, float z) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glScalef(x, y, z))) return;
        RenderContext.scale(x, y, z);
    }

    public static void glScaled(double x, double y, double z) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glScaled(x, y, z))) return;
        RenderContext.scale((float) x, (float) y, (float) z);
    }

    public static void glLoadIdentity() {
        if (DisplayLists.recording() && DisplayLists.record(() -> glLoadIdentity())) return;
        RenderContext.loadIdentity();
    }

    public static void glMatrixMode(int mode) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glMatrixMode(mode))) return;
        RenderContext.matrixMode(mode);
    }

    /** Multiplies the emulated model-view matrix by a column-major 4x4 matrix (the buffer's next 16 values). */
    public static void glMultMatrix(FloatBuffer m) {
        if (m == null || m.remaining() < 16) return;
        org.joml.Matrix4f matrix = new org.joml.Matrix4f().set(m.position(), m);
        mcc$multMatrix(matrix);
    }

    public static void glMultMatrix(java.nio.DoubleBuffer m) {
        if (m == null || m.remaining() < 16) return;
        org.joml.Matrix4f matrix = new org.joml.Matrix4f(new org.joml.Matrix4d().set(m.position(), m));
        mcc$multMatrix(matrix);
    }

    private static void mcc$multMatrix(org.joml.Matrix4f matrix) {
        if (DisplayLists.recording() && DisplayLists.record(() -> mcc$multMatrix(matrix))) return;
        if (RenderContext.multMatrix(matrix)) return; // the texture or projection matrix
        var pose = RenderContext.pose();
        if (pose == null) return;
        var last = pose.last();
        last.pose().mul(matrix);
        org.joml.Matrix3f normal = new org.joml.Matrix3f(matrix);
        if (Math.abs(normal.determinant()) > 1.0E-12F) last.normal().mul(normal.invert().transpose());
    }

    // ------------------------------------------------------------------ color

    /**
     * The current colour; between glBegin and glEnd it is also the following vertices' own colour, as in GL (the colour
     * array of a glDrawElements: CustomOreGen's wireframes took the last vertex's colour for a whole batch and came out banded).
     */
    private static void mcc$color(float r, float g, float b, float a) {
        RenderContext.color(r, g, b, a);
        if (RenderContext.immediate().isDrawing()) RenderContext.immediate().color(r, g, b, a);
    }

    public static void glColor4f(float r, float g, float b, float a) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glColor4f(r, g, b, a))) return;
        mcc$color(r, g, b, a);
    }

    public static void glColor3f(float r, float g, float b) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glColor3f(r, g, b))) return;
        mcc$color(r, g, b, 1.0F);
    }

    public static void glColor4d(double r, double g, double b, double a) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glColor4d(r, g, b, a))) return;
        mcc$color((float) r, (float) g, (float) b, (float) a);
    }

    public static void glColor3d(double r, double g, double b) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glColor3d(r, g, b))) return;
        mcc$color((float) r, (float) g, (float) b, 1.0F);
    }

    public static void glColor4ub(byte r, byte g, byte b, byte a) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glColor4ub(r, g, b, a))) return;
        mcc$color((r & 255) / 255F, (g & 255) / 255F, (b & 255) / 255F, (a & 255) / 255F);
    }

    public static void glColor3ub(byte r, byte g, byte b) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glColor3ub(r, g, b))) return;
        mcc$color((r & 255) / 255F, (g & 255) / 255F, (b & 255) / 255F, 1.0F);
    }

    // ------------------------------------------------------------------ capabilities

    public static void glEnable(int cap) {
        if (!RenderSystem.isOnRenderThread()) return; // a block renderer running on a chunk-building thread: nothing to draw into
        if (DisplayLists.recording() && DisplayLists.record(() -> glEnable(cap))) return;
        if (cap == GL_STENCIL_TEST) RenderContext.beforeClear();
        mcc$track(cap, true);
        org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.mcc$beforeGlChange(cap);
        switch (cap) {
            case GL_BLEND -> RenderSystem.enableBlend();
            case GL_DEPTH_TEST -> RenderSystem.enableDepthTest();
            case GL_CULL_FACE -> RenderSystem.enableCull();
            case GL_SCISSOR_TEST -> GlStateManager._enableScissorTest();
            case GL_STENCIL_TEST -> org.lwjgl.opengl.GL11.glEnable(cap);
            case GL_POLYGON_OFFSET_FILL -> RenderSystem.enablePolygonOffset();
            case GL_COLOR_LOGIC_OP -> RenderSystem.enableColorLogicOp();
            default -> {
                // GL_LIGHTING, GL_ALPHA_TEST, GL_TEXTURE_2D, GL_RESCALE_NORMAL, GL_COLOR_MATERIAL, GL_FOG, light sources:
                // fixed-function state with no core-profile equivalent; modern shaders handle these.
            }
        }
    }

    private static void mcc$track(int cap, boolean on) {
        switch (cap) {
            case 3553 -> org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.setUnitTexture2d(on); // GL_TEXTURE_2D of the active unit
            case 3042 -> org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.setBlend(on); // GL_BLEND
            case 3008 -> RenderContext.setAlphaTest(on); // GL_ALPHA_TEST
            case 2929 -> org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.setDepthTest(on); // GL_DEPTH_TEST
            case 2884 -> org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.setCull(on); // GL_CULL_FACE
            case 2896 -> org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.setLighting(on); // GL_LIGHTING
            case 0x0C60, 0x0C61, 0x0C62, 0x0C63 -> org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.mcc$texGenEnable(cap - 0x0C60, on); // GL_TEXTURE_GEN_S..Q
            default -> {
            }
        }
    }

    public static void glDisable(int cap) {
        if (!RenderSystem.isOnRenderThread()) return; // a block renderer running on a chunk-building thread: nothing to draw into
        if (DisplayLists.recording() && DisplayLists.record(() -> glDisable(cap))) return;
        if (cap == GL_STENCIL_TEST) RenderContext.beforeClear();
        mcc$track(cap, false);
        org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.mcc$beforeGlChange(cap);
        switch (cap) {
            case GL_BLEND -> RenderSystem.disableBlend();
            case GL_DEPTH_TEST -> RenderSystem.disableDepthTest();
            case GL_CULL_FACE -> RenderSystem.disableCull();
            case GL_SCISSOR_TEST -> GlStateManager._disableScissorTest();
            case GL_STENCIL_TEST -> org.lwjgl.opengl.GL11.glDisable(cap);
            case GL_POLYGON_OFFSET_FILL -> RenderSystem.disablePolygonOffset();
            case GL_COLOR_LOGIC_OP -> RenderSystem.disableColorLogicOp();
            default -> {
            }
        }
    }

    /** Flush queued legacy GUI geometry before changing the stencil state it was drawn under. */
    private static void beforeStencil() {
        RenderContext.beforeClear();
        RenderContext.mcc$beforeGlChange(GL_STENCIL_TEST);
    }

    public static void glStencilFunc(int func, int ref, int mask) {
        if (!RenderSystem.isOnRenderThread()) return;
        if (DisplayLists.recording() && DisplayLists.record(() -> glStencilFunc(func, ref, mask))) return;
        beforeStencil();
        RenderContext.mcc$stencilFunc(func, ref, mask);
    }

    public static void glStencilMask(int mask) {
        if (!RenderSystem.isOnRenderThread()) return;
        if (DisplayLists.recording() && DisplayLists.record(() -> glStencilMask(mask))) return;
        beforeStencil();
        GlStateManager._stencilMask(mask);
        org.lwjgl.opengl.GL11.glStencilMask(mask);
    }

    public static void glStencilOp(int fail, int depthFail, int depthPass) {
        if (!RenderSystem.isOnRenderThread()) return;
        if (DisplayLists.recording() && DisplayLists.record(() -> glStencilOp(fail, depthFail, depthPass))) return;
        beforeStencil();
        if (validStencilOp(fail) && validStencilOp(depthFail) && validStencilOp(depthPass))
            GlStateManager._stencilOp(fail, depthFail, depthPass);
        org.lwjgl.opengl.GL11.glStencilOp(fail, depthFail, depthPass);
    }

    private static boolean validStencilOp(int op) {
        return op == GL_ZERO || op == GL_KEEP || op == GL_REPLACE || op == GL_INCR || op == GL_DECR
                || op == GL_INVERT || op == org.lwjgl.opengl.GL14.GL_INCR_WRAP || op == org.lwjgl.opengl.GL14.GL_DECR_WRAP;
    }

    public static void glClearStencil(int value) {
        if (!RenderSystem.isOnRenderThread()) return;
        if (DisplayLists.recording() && DisplayLists.record(() -> glClearStencil(value))) return;
        beforeStencil();
        org.lwjgl.opengl.GL11.glClearStencil(value);
    }

    public static void glBlendFunc(int src, int dst) {
        if (!RenderSystem.isOnRenderThread()) return; // a block renderer running on a chunk-building thread: nothing to draw into
        if (DisplayLists.recording() && DisplayLists.record(() -> glBlendFunc(src, dst))) return;
        // emulated state first: a screen flushes what it batched under the previous function, which puts that one back
        org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.setBlendFunc(src, dst);
        org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.mcc$beforeGlChange(0x0BE1); // GL_BLEND_SRC
        RenderSystem.blendFunc(src, dst);
    }

    public static void glDepthMask(boolean flag) {
        if (!RenderSystem.isOnRenderThread()) return; // a block renderer running on a chunk-building thread: nothing to draw into
        if (DisplayLists.recording() && DisplayLists.record(() -> glDepthMask(flag))) return;
        RenderContext.setDepthWrite(flag);
        RenderContext.mcc$beforeGlChange(0x0B72); // GL_DEPTH_WRITEMASK
        RenderSystem.depthMask(flag);
    }

    public static void glDepthFunc(int func) {
        if (!RenderSystem.isOnRenderThread()) return;
        if (DisplayLists.recording() && DisplayLists.record(() -> glDepthFunc(func))) return;
        RenderContext.setDepthFunc(func);
        RenderContext.mcc$beforeGlChange(0x0B74); // GL_DEPTH_FUNC
        RenderSystem.depthFunc(func);
    }

    public static void glColorMask(boolean r, boolean g, boolean b, boolean a) {
        if (!RenderSystem.isOnRenderThread()) return;
        if (DisplayLists.recording() && DisplayLists.record(() -> glColorMask(r, g, b, a))) return;
        RenderContext.setColorWrite(r, g, b, a);
        RenderContext.mcc$beforeGlChange(0x0C23); // GL_COLOR_WRITEMASK
        RenderSystem.colorMask(r, g, b, a);
    }

    public static void glClear(int mask) {
        if (!RenderSystem.isOnRenderThread()) return;
        if (DisplayLists.recording() && DisplayLists.record(() -> glClear(mask))) return;
        RenderContext.beforeClear();
        org.lwjgl.opengl.GL11.glClear(mask);
    }

    public static void glAlphaFunc(int func, float ref) {
        if (!RenderSystem.isOnRenderThread()) return;
        if (DisplayLists.recording() && DisplayLists.record(() -> glAlphaFunc(func, ref))) return;
        if (func < 512 || func > 519) return;
        RenderContext.setAlphaFunc(func, ref);
        GlNotes.partialAlpha("glAlphaFunc");
    }

    public static void glShadeModel(int mode) {
        GlNotes.unemulated("glShadeModel");
    }

    public static void glNormal3f(float x, float y, float z) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glNormal3f(x, y, z))) return;
        RenderContext.immediate().normal(x, y, z);
    }

    public static void glLightModel(int pname, FloatBuffer params) {
        GlNotes.unemulated("glLightModel");
    }

    /** Saves the emulated state (blending, depth, enables, colour) that the legacy code changes until glPopAttrib. */
    public static void glPushAttrib(int mask) {
        if (!RenderSystem.isOnRenderThread()) return;
        if (DisplayLists.recording() && DisplayLists.record(() -> glPushAttrib(mask))) return;
        RenderContext.pushAttrib(mask);
    }

    public static void glPopAttrib() {
        if (!RenderSystem.isOnRenderThread()) return;
        if (DisplayLists.recording() && DisplayLists.record(GL11::glPopAttrib)) return;
        RenderContext.popAttrib();
    }

    public static void glCallList(int list) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glCallList(list))) return;
        DisplayLists.call(list);
    }

    private static int mcc$listBase;

    /** Legacy geometry is drawn in batches later, so the real polygon mode would not apply to it: line mode is emulated. */
    public static void glPolygonMode(int face, int mode) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glPolygonMode(face, mode))) return;
        RenderContext.setLineMode(mode == 0x1B01); // GL_LINE
    }

    /** Offset added to every id {@code glCallLists} calls. */
    public static void glListBase(int base) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glListBase(base))) return;
        mcc$listBase = base;
    }

    // Several emulated display lists at once (CustomOreGen's wireframes): the real call knows nothing of the emulated ids.
    public static void glCallLists(java.nio.IntBuffer lists) {
        for (int i = lists.position(); i < lists.limit(); i++) glCallList(mcc$listBase + lists.get(i));
    }

    public static void glCallLists(java.nio.ShortBuffer lists) {
        for (int i = lists.position(); i < lists.limit(); i++) glCallList(mcc$listBase + (lists.get(i) & 0xFFFF));
    }

    public static void glCallLists(java.nio.ByteBuffer lists) {
        for (int i = lists.position(); i < lists.limit(); i++) glCallList(mcc$listBase + (lists.get(i) & 0xFF));
    }

    public static int glGenLists(int range) {
        return DisplayLists.generate(range);
    }

    public static void glNewList(int list, int mode) {
        DisplayLists.begin(list, mode);
    }

    /**
     * Whether the id names a compiled list. Traincraft's TMT models call their cached list only while this is true and drop their
     * geometry once it is compiled, so with an always-false answer every model drawn through ModelBase.render() vanished after one frame.
     */
    public static boolean glIsList(int list) {
        return DisplayLists.exists(list);
    }

    public static void glEndList() {
        DisplayLists.end();
    }

    public static void glDeleteLists(int list, int range) {
        DisplayLists.delete(list, range);
    }

    // ------------------------------------------------------------------ immediate mode

    // glBegin/glEnd vertices are per thread: RenderContext.immediate()

    public static void glBegin(int mode) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glBegin(mode))) return;
        RenderContext.immediate().begin(mode);
    }

    public static void glEnd() {
        if (DisplayLists.recording() && DisplayLists.record(() -> glEnd())) return;
        if (RenderContext.immediate().isDrawing()) RenderContext.immediate().end();
    }

    public static void glVertex3f(float x, float y, float z) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glVertex3f(x, y, z))) return;
        RenderContext.immediate().vertex(x, y, z);
    }

    public static void glVertex3d(double x, double y, double z) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glVertex3d(x, y, z))) return;
        RenderContext.immediate().vertex(x, y, z);
    }

    public static void glVertex2f(float x, float y) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glVertex2f(x, y))) return;
        RenderContext.immediate().vertex(x, y, 0);
    }

    public static void glVertex2i(int x, int y) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glVertex2i(x, y))) return;
        RenderContext.immediate().vertex(x, y, 0);
    }

    public static void glTexCoord2f(float u, float v) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glTexCoord2f(u, v))) return;
        RenderContext.immediate().uv(u, v);
    }

    public static void glTexCoord2d(double u, double v) {
        if (DisplayLists.recording() && DisplayLists.record(() -> glTexCoord2d(u, v))) return;
        RenderContext.immediate().uv(u, v);
    }

    // ------------------------------------------------------------------ fixed-function vertex arrays

    public static void glEnableClientState(int array) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.enable(array, true);
    }

    public static void glDisableClientState(int array) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.enable(array, false);
    }

    public static void glVertexPointer(int size, int type, int stride, long offset) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.setPointer(0x8074, size, type, stride, offset);
    }

    public static void glNormalPointer(int type, int stride, long offset) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.setPointer(0x8075, 3, type, stride, offset);
    }

    public static void glTexCoordPointer(int size, int type, int stride, long offset) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.setPointer(0x8078, size, type, stride, offset);
    }

    public static void glColorPointer(int size, int type, int stride, long offset) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.setPointer(0x8076, size, type, stride, offset);
    }

    public static void glVertexPointer(int size, int stride, FloatBuffer data) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.setPointer(0x8074, size, 0x1406, stride, data);
    }

    public static void glNormalPointer(int stride, FloatBuffer data) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.setPointer(0x8075, 3, 0x1406, stride, data);
    }

    public static void glTexCoordPointer(int size, int stride, FloatBuffer data) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.setPointer(0x8078, size, 0x1406, stride, data);
    }

    public static void glColorPointer(int size, boolean unsigned, int stride, java.nio.ByteBuffer data) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.setPointer(0x8076, size, unsigned ? 0x1401 : 0x1400, stride, data);
    }

    public static void glColorPointer(int size, int type, int stride, java.nio.ByteBuffer data) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.setPointer(0x8076, size, type, stride, data);
    }

    public static void glColorPointer(int size, int stride, FloatBuffer data) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.setPointer(0x8076, size, 0x1406, stride, data);
    }

    public static void glDrawArrays(int mode, int first, int count) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.draw(mode, first, count, ARRAYS);
    }

    // Indexed draws read the emulated arrays too: the real core-profile call has no QUADS mode and no client arrays.
    public static void glDrawElements(int mode, java.nio.IntBuffer indices) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.drawElements(mode, indices, 0x1405, ARRAYS);
    }

    public static void glDrawElements(int mode, java.nio.ShortBuffer indices) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.drawElements(mode, indices, 0x1403, ARRAYS);
    }

    public static void glDrawElements(int mode, java.nio.ByteBuffer indices) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.drawElements(mode, indices, 0x1401, ARRAYS);
    }

    public static void glDrawElements(int mode, int type, java.nio.ByteBuffer indices) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.drawElements(mode, indices, type, ARRAYS);
    }

    public static void glDrawElements(int mode, int count, int type, long offset) {
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.drawElements(mode, count, type, offset, ARRAYS);
    }

    private static final org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.Emitter ARRAYS = new org.kylepitcock.legacyconnector.v1_7_10.client.ClientArrays.Emitter() {
        @Override
        public void begin(int m) {
            glBegin(m);
        }

        @Override
        public void texCoord(float u, float v) {
            glTexCoord2f(u, v);
        }

        @Override
        public void color(float r, float g, float b, float a) {
            glColor4f(r, g, b, a);
        }

        @Override
        public void normal(float x, float y, float z) {
            glNormal3f(x, y, z);
        }

        @Override
        public void vertex(float x, float y, float z) {
            glVertex3f(x, y, z);
        }

        @Override
        public void end() {
            glEnd();
        }
    };
}
