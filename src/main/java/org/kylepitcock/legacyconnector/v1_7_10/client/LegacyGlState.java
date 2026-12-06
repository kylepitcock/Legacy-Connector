package org.kylepitcock.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.platform.GlStateManager;

/**
 * The real GL state legacy code changed inside a render context, put back when the outermost context ends. Legacy
 * {@code glDisable(GL_DEPTH_TEST)}, {@code glDepthMask(false)}, {@code glDisable(GL_CULL_FACE)}, {@code glColorMask}, blending
 * and polygon offset go straight to {@code RenderSystem}; modern render types only set the parts they differ in from the
 * defaults, so a leftover depth mask or colour mask made later modern drawing (and Iris's passes) skip depth or colour
 * writes. Each part is saved the first time legacy code changes it, from GlStateManager's own cache (no GL query: a
 * {@code glGet} can stall a threaded driver, and a context is entered for every legacy tile entity and entity drawn).
 */
final class LegacyGlState {
    static final int DEPTH_TEST = 1, BLEND = 2, CULL = 4, DEPTH_MASK = 8, COLOR_MASK = 16, BLEND_FUNC = 32, POLYGON_OFFSET = 64,
            LOGIC_OP = 128, DEPTH_FUNC = 256, SCISSOR = 512, BLEND_EQUATION = 1024, CULL_FACE = 2048, FRONT_FACE = 4096, STENCIL = 8192;

    /**
     * Parts a modern render type leaves as it finds them (depth and colour writes, cull face and winding, polygon offset, logic op,
     * scissor, blend equation): a change to one also reaches whatever is batched but not drawn yet. Depth test, depth function, blend and
     * culling on or off are set by the types that depend on them.
     */
    static boolean keptByRenderTypes(int part) {
        return (part & (DEPTH_MASK | COLOR_MASK | CULL_FACE | FRONT_FACE | POLYGON_OFFSET | LOGIC_OP | SCISSOR | BLEND_EQUATION | STENCIL)) != 0;
    }

    private int saved;
    /** Real GL changes legacy code announced so far (a display list that makes some cannot be baked: the changes would only happen once). */
    int changes;
    private boolean depthTest, blend, cull, depthMask, polygonOffset, logicOp, scissor, red, green, blue, alpha;
    private int depthFunc, srcRgb, dstRgb, srcAlpha, dstAlpha;
    private boolean stencil;
    private int stencilClear;
    private final int[] stencilFront = new int[7], stencilBack = new int[7];

    private static void readStencil(int[] into, int[] names) {
        for (int i = 0; i < names.length; i++) into[i] = org.lwjgl.opengl.GL11.glGetInteger(names[i]);
    }

    private static void restoreStencil(int face, int[] v) {
        org.lwjgl.opengl.GL20.glStencilFuncSeparate(face, v[0], v[1], v[2]);
        org.lwjgl.opengl.GL20.glStencilMaskSeparate(face, v[3]);
        org.lwjgl.opengl.GL20.glStencilOpSeparate(face, v[4], v[5], v[6]);
    }

    /** Remembers the current value of a part before legacy code changes it (once per context). */
    void save(int part) {
        changes++;
        if ((saved & part) != 0) return;
        saved |= part;
        switch (part) {
            case DEPTH_TEST -> depthTest = GlStateManager.DEPTH.mode.enabled;
            case BLEND -> blend = GlStateManager.BLEND.mode.enabled;
            case CULL -> cull = GlStateManager.CULL.enable.enabled;
            case DEPTH_MASK -> depthMask = GlStateManager.DEPTH.mask;
            case COLOR_MASK -> {
                red = GlStateManager.COLOR_MASK.red;
                green = GlStateManager.COLOR_MASK.green;
                blue = GlStateManager.COLOR_MASK.blue;
                alpha = GlStateManager.COLOR_MASK.alpha;
            }
            case BLEND_FUNC -> {
                srcRgb = GlStateManager.BLEND.srcRgb;
                dstRgb = GlStateManager.BLEND.dstRgb;
                srcAlpha = GlStateManager.BLEND.srcAlpha;
                dstAlpha = GlStateManager.BLEND.dstAlpha;
            }
            case POLYGON_OFFSET -> polygonOffset = GlStateManager.POLY_OFFSET.fill.enabled;
            case LOGIC_OP -> logicOp = GlStateManager.COLOR_LOGIC.enable.enabled;
            case DEPTH_FUNC -> depthFunc = GlStateManager.DEPTH.func;
            case SCISSOR -> scissor = GlStateManager.SCISSOR.mode.enabled;
            case STENCIL -> {
                stencil = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_STENCIL_TEST);
                stencilClear = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_STENCIL_CLEAR_VALUE);
                readStencil(stencilFront, new int[] {0x0B92, 0x0B97, 0x0B93, 0x0B98, 0x0B94, 0x0B95, 0x0B96});
                readStencil(stencilBack, new int[] {0x8800, 0x8CA3, 0x8CA4, 0x8CA5, 0x8801, 0x8802, 0x8803});
            }
            case CULL_FACE, FRONT_FACE -> {
                // not cached by GlStateManager: modern code runs with GL_BACK / GL_CCW, which is what is put back
            }
            case BLEND_EQUATION -> {
                // not cached by GlStateManager: modern code draws with GL_FUNC_ADD and only changes it around its own draws
            }
            default -> saved &= ~part;
        }
    }

    /** Puts every saved part back (render thread only) and forgets them. */
    void restore() {
        int s = saved;
        if (s == 0) return;
        saved = 0;
        if ((s & DEPTH_TEST) != 0) {
            if (depthTest) GlStateManager._enableDepthTest();
            else GlStateManager._disableDepthTest();
        }
        if ((s & BLEND) != 0) {
            if (blend) GlStateManager._enableBlend();
            else GlStateManager._disableBlend();
        }
        if ((s & CULL) != 0) {
            if (cull) GlStateManager._enableCull();
            else GlStateManager._disableCull();
        }
        if ((s & DEPTH_MASK) != 0) GlStateManager._depthMask(depthMask);
        if ((s & COLOR_MASK) != 0) GlStateManager._colorMask(red, green, blue, alpha);
        if ((s & BLEND_FUNC) != 0) GlStateManager._blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
        if ((s & POLYGON_OFFSET) != 0) {
            if (polygonOffset) GlStateManager._enablePolygonOffset();
            else GlStateManager._disablePolygonOffset();
        }
        if ((s & LOGIC_OP) != 0) {
            if (logicOp) GlStateManager._enableColorLogicOp();
            else GlStateManager._disableColorLogicOp();
        }
        if ((s & DEPTH_FUNC) != 0) GlStateManager._depthFunc(depthFunc);
        if ((s & SCISSOR) != 0) {
            if (scissor) GlStateManager._enableScissorTest();
            else GlStateManager._disableScissorTest();
        }
        if ((s & STENCIL) != 0) {
            org.lwjgl.opengl.GL11.glClearStencil(stencilClear);
            // Synchronize Minecraft's cached front-face state, then restore each face exactly.
            RenderContext.mcc$stencilFunc(stencilFront[0], stencilFront[1], stencilFront[2]);
            GlStateManager._stencilMask(stencilFront[3]);
            GlStateManager._stencilOp(stencilFront[4], stencilFront[5], stencilFront[6]);
            restoreStencil(org.lwjgl.opengl.GL11.GL_FRONT, stencilFront);
            restoreStencil(org.lwjgl.opengl.GL11.GL_BACK, stencilBack);
            if (stencil) org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_STENCIL_TEST);
            else org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_STENCIL_TEST);
        }
        if ((s & CULL_FACE) != 0) org.lwjgl.opengl.GL11.glCullFace(1029); // GL_BACK
        if ((s & FRONT_FACE) != 0) org.lwjgl.opengl.GL11.glFrontFace(2305); // GL_CCW
        if ((s & BLEND_EQUATION) != 0) GlStateManager._blendEquation(32774); // GL_FUNC_ADD
    }

    /** Forgets what was saved without restoring (a context left on another thread). */
    void clear() {
        saved = 0;
    }

    boolean saved(int part) { return (saved & part) != 0; }
}
