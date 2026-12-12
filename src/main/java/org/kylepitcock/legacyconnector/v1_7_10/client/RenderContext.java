package org.kylepitcock.legacyconnector.v1_7_10.client;

import org.kylepitcock.legacyconnector.core.flags.Flags;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.kylepitcock.legacyconnector.compat.IrisState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

/**
 * The "OpenGL state" legacy rendering code believes it is manipulating.
 *
 * <p>1.7.10 renderers drew with immediate-mode OpenGL: push a matrix, translate/rotate, bind a texture, set a color,
 * draw. Minecraft 1.21 renders with a core-profile pipeline where those calls do not exist. While a legacy
 * renderer runs, this context points at the modern target (a {@link GuiGraphics} for screens, or a
 * {@link PoseStack} plus {@link MultiBufferSource} for tile entity/item rendering) and the shim's GL11, texture
 * manager and model classes translate each legacy call into operations on it.</p>
 *
 * <p>The emulated state is per thread ({@link State}): the render thread draws while chunk-meshing threads capture legacy block
 * renderers into baked quads, and each sees only its own frames, colour, texture, enables, matrix modes and immediate-mode
 * vertices (the Tessellator is per thread too, {@code Tessellator.mcc$get$instance}). The render thread therefore never waits for a
 * chunk thread. Captures still run one at a time ({@link #CAPTURE_LOCK}): legacy block renderers were written for 1.7.10's single
 * chunk-rendering thread and keep scratch state in static fields of their own. Contexts nest (a TESR may render an item that uses
 * another renderer).</p>
 */
public final class RenderContext {
    /** The local player (client only; kept here so the common event bridge never links the LocalPlayer class). */
    public static net.minecraft.world.entity.Entity localPlayer() {
        return net.minecraft.client.Minecraft.getInstance().player;
    }

    /** {@code open}: the matrices this frame's legacy code pushed and has not popped yet (what the frame may still pop at its end). */
    private record Frame(GuiGraphics gui, PoseStack pose, MultiBufferSource buffers, int light, int overlay, PoseStack.Pose base, boolean locked,
            int kind, boolean exactDepthState, int[] open, boolean isolated) {
        Frame(GuiGraphics gui, PoseStack pose, MultiBufferSource buffers, int light, int overlay, PoseStack.Pose base, boolean locked, int kind) {
            this(gui, pose, buffers, light, overlay, base, locked, kind, false, new int[1], false);
        }
        Frame(GuiGraphics gui, PoseStack pose, MultiBufferSource buffers, int light, int overlay, PoseStack.Pose base, boolean locked, int kind, boolean exactDepthState) {
            this(gui, pose, buffers, light, overlay, base, locked, kind, exactDepthState, new int[1], false);
        }
    }

    /** Matrix state owned by the caller of a GUI frame, including a surrounding legacy projection. */
    private record GuiMatrices(int mode, org.joml.Matrix4f projection, java.util.List<org.joml.Matrix4f> projectionStack,
            org.joml.Matrix4f texture, java.util.List<org.joml.Matrix4f> textureStack) {}

    private static void beginMatrixScope(State s, PoseStack pose) {
        s.guiMatrices.push(new GuiMatrices(s.matrixMode, s.projection == null ? null : new org.joml.Matrix4f(s.projection),
                copyMatrices(s.projectionStack), s.textureMatrix == null ? null : new org.joml.Matrix4f(s.textureMatrix), copyMatrices(s.textureStack)));
        pose.pushPose();
    }

    private static java.util.List<org.joml.Matrix4f> copyMatrices(Deque<org.joml.Matrix4f> stack) {
        return stack.stream().map(org.joml.Matrix4f::new).toList();
    }

    /** What a world context draws: objects (tile entities, entities, overlays), a sky, or particles (see {@link #geometryBuffer}). */
    public static final int KIND_WORLD = 0, KIND_SKY = 1, KIND_PARTICLES = 2;

    /** Swallows geometry that must not be drawn (overlays and glows in Iris's shadow pass). */
    private static final VertexConsumer DISCARD = new VertexConsumer() {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    };

    private static final ResourceLocation UNKNOWN_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/unknown_pack.png");
    private static final int GL_MODELVIEW = 5888, GL_PROJECTION = 5889, GL_TEXTURE = 5890;

    /** Everything a legacy renderer can change, for one thread. */
    static final class State {
        /** Whether the draw call in progress is in Iris's shadow pass: 0 not asked yet, 1 yes, 2 no (see line()). */
        byte shadowCache;
        VertexConsumer lineBuffer;
        boolean lineBufferDepth;
        float lineBufferWidth;
        /** glLineWidth as the mod last set it, 0 if it set none. */
        float lineWidth;
        final Deque<Frame> frames = new ArrayDeque<>();
        final Deque<GuiMatrices> guiMatrices = new ArrayDeque<>();
        Capture capture;
        final Deque<float[]> itemBrightness = new ArrayDeque<>();
        /** The slot's own pose while an item renderer draws a flat slot icon, else null (see {@link #setFlatSlot}). */
        PoseStack.Pose flatSlot;
        /** The 1.4.7 sprite sheet path last bound by string (null when a texture was bound by location). */
        String sheet;
        /** 1.4.7: the sheet of the block being captured, which Forge had bound before its renderer ran (see {@link #setDefaultSheet}). */
        String defaultSheet;
        /**
         * Vertices still to be tagged as carrying atlas UVs after an atlas icon's UVs were read (see {@link #noteAtlasUv}). Tagged per vertex, not per
         * captured quad: the Tessellator emits a block's quads only at draw(), after all its faces read their icons.
         */
        int atlasUvLeft;
        /** glBegin/glEnd geometry (GL11's immediate mode). */
        final LegacyVertices immediate = new LegacyVertices();
        /** {@code glPolygonMode(..., GL_LINE)}: filled primitives are drawn as their edges (CustomOreGen's wireframes). */
        boolean lineMode;
        ResourceLocation texture = UNKNOWN_TEXTURE;
        float r = 1, g = 1, b = 1, a = 1;
        /** While a display list is baked: 1 until the list sets a colour itself, 2 after; 0 when none is. {@link #bakeColorDep}: it read the colour it was called with first. */
        int bakeColor;
        boolean bakeColorDep;
        /** Matrices pushed by legacy code outside any context (should be rare): count only, so pops stay balanced. */
        int strayPushes;
        boolean texture2d = true;
        boolean alphaTest = true;
        int alphaFunc = 516; // Vanilla Minecraft enables GL_GREATER, 0.1 during client startup.
        float alphaRef = 0.1f;
        boolean blend;
        boolean cull;
        boolean depthTest = true;
        boolean additive;
        /** Additive with the source weighted by alpha (GL_SRC_ALPHA, GL_ONE) rather than GL_ONE, GL_ONE. */
        boolean additiveAlpha;
        boolean lighting = true;
        int forcedLight = -1;
        /** The emulated active texture unit, relative to GL_TEXTURE0. */
        int activeUnit;
        /** GL_TEXTURE_2D on the lightmap unit: off, the lightmap was not applied and legacy geometry drew full bright. */
        boolean lightmap = true;
        boolean legacyDepthTest = true;
        int blendSrc = 770, blendDst = 771; // GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA
        /** glBlendFuncSeparate's alpha factors when they differ from the colour ones (and from the default 1, 0); -1 otherwise. */
        int blendSrcA = -1, blendDstA = -1;
        int depthFunc = 515; // GL_LEQUAL
        boolean depthWrite = true;
        int colorWrite = 0xF; // r, g, b, a bits
        long quadCount;
        double[] bounds;
        boolean flatGuiQuad;
        boolean armorLayering;
        final ArrayDeque<Attribs> attribs = new ArrayDeque<>();
        int matrixMode = GL_MODELVIEW;
        /** The emulated texture matrix applied to legacy texture coordinates; null is the identity. */
        org.joml.Matrix4f textureMatrix;
        final Deque<org.joml.Matrix4f> textureStack = new ArrayDeque<>();
        /** Emulated glTexGen per texture coordinate S, T, R, Q (end-portal style effects): enabled, mode, object and eye planes. */
        final boolean[] texGenOn = new boolean[4];
        final int[] texGenMode = {0x2400, 0x2400, 0x2400, 0x2400};
        final float[][] texGenObjPlane = {{1, 0, 0, 0}, {0, 1, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}};
        final float[][] texGenEyePlane = {{1, 0, 0, 0}, {0, 1, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}};
        int texGenMask;
        boolean texGenSub;
        /** The legacy projection while legacy code has replaced the modern one; null while it has not. */
        org.joml.Matrix4f projection;
        final Deque<org.joml.Matrix4f> projectionStack = new ArrayDeque<>();
        org.joml.Matrix4f savedProjection;
        com.mojang.blaze3d.vertex.VertexSorting savedSorting;
        org.joml.Matrix4f savedModelView;
        PoseStack.Pose foldedPose;
        /** The legacy code loaded the identity into the model-view before starting its own projection (a HUD that draws in normalised coordinates). */
        boolean modelIdentityPending;
        /** Scratch for {@link #quad}: the corners with the texture matrix applied. */
        final double[][] uvScratch = {new double[8], new double[8], new double[8], new double[8]};
        final org.joml.Vector4f uv = new org.joml.Vector4f();
        final org.joml.Vector3f normal = new org.joml.Vector3f();
        /** Scratch for {@link #rotate} (PoseStack.mulPose does not keep it). */
        final Quaternionf rotation = new Quaternionf();
        /** Set while LegacyVertices emits a draw: the state is fixed for its quads, so their buffer is looked up once ({@link #drawBuffer}). */
        boolean inDraw;
        VertexConsumer drawBuffer;
        /** While a draw is emitted: the colour its corners without a colour of their own take ({@link #color(State, double[])}). */
        boolean drawColorSet;
        long drawColor;
        /** The real GL state legacy code changed in this thread's outermost context, put back when it ends. */
        final LegacyGlState gl = new LegacyGlState();
    }

    private static final ThreadLocal<State> STATE = ThreadLocal.withInitial(State::new);

    private record Cached(Thread thread, State state) {}

    private static volatile Cached cached;

    /**
     * This thread's state. The render thread asks for it several times per emulated GL call (a wireframe is thousands of calls per frame) and a
     * ThreadLocal lookup in a crowded thread map was the biggest single cost of drawing one: the last thread's state is kept beside it.
     */
    private static State st() {
        Thread t = Thread.currentThread();
        Cached c = cached;
        if (c != null && c.thread == t) return c.state;
        State s = STATE.get();
        cached = new Cached(t, s);
        return s;
    }

    /**
     * Captures (chunk-meshing threads, and the render thread's own synchronous rebuilds) run one at a time, as legacy block renderers
     * did on 1.7.10's single chunk thread. Reentrant for nested frames on one thread.
     */
    /** {@code -Dlegacyconnector.itemLock=false} turns off the lock {@link #beginItem} forces (measurement A/B for #293). */
    private static final boolean ITEM_LOCK = !"false".equals(Flags.ITEM_LOCK.get());
    private static final boolean RENDER_LOCK =Flags.RENDER_LOCK.on();
    /** Fair when the render thread takes it too: chunk threads re-taking it back to back must not starve the frame. */
    private static final java.util.concurrent.locks.ReentrantLock CAPTURE_LOCK = new java.util.concurrent.locks.ReentrantLock(true);
    /**
     * {@code -Dlegacyconnector.renderLock=true}: the render thread takes {@link #CAPTURE_LOCK} for every legacy render too, as
     * before the state was made per thread (a mod whose block renderer and tile/item renderer share static scratch state).
     */

    /** Geometry drawn while capturing: quads of {x, y, z, u, v, argb, light, own colour, own light} corners (flat) and their face normals. */
    public static final class Capture {
        /** Doubles per corner, corners per quad. */
        public static final int STRIDE = LegacyVertices.STRIDE, CORNERS = 4;
        private double[] corners = new double[STRIDE * CORNERS * 16];
        private float[] normals = new float[3 * 16];
        private int quads;
        /** The texture bound when each quad was drawn (null: the block atlas). */
        private ResourceLocation[] textures = new ResourceLocation[16];
        /** The 1.4.7 sprite sheet path bound when each quad was drawn (null: none; the quad's UVs are atlas UVs). */
        private String[] sheets = new String[16];

        public String sheet(int q) {
            return sheets[q];
        }

        /** The texture the renderer had bound when quad {@code q} was drawn. */
        public ResourceLocation texture(int q) {
            return textures[q];
        }

        public int size() {
            return quads;
        }

        public boolean isEmpty() {
            return quads == 0;
        }

        /** Component {@code k} of corner {@code i} of quad {@code q}. */
        public double get(int q, int i, int k) {
            return corners[(q * CORNERS + i) * STRIDE + k];
        }

        public float normal(int q, int k) {
            return normals[q * 3 + k];
        }

        /** Whether corner {@code i} of quad {@code q} carries its own colour. */
        public boolean ownColor(int q, int i) {
            return corners[(q * CORNERS + i) * STRIDE + 7] != 0.0D;
        }

        private int add() {
            if ((quads + 1) * STRIDE * CORNERS > corners.length) corners = java.util.Arrays.copyOf(corners, corners.length * 2);
            if ((quads + 1) * 3 > normals.length) normals = java.util.Arrays.copyOf(normals, normals.length * 2);
            if (quads + 1 > textures.length) {
                textures = java.util.Arrays.copyOf(textures, textures.length * 2);
                sheets = java.util.Arrays.copyOf(sheets, sheets.length * 2);
            }
            return quads++;
        }
    }

    static State state() {
        return st();
    }

    /**
     * Draws the geometry batched so far into the render target bound now. A legacy renderer that draws into its own framebuffer and
     * then binds another one (1.12.2 Betweenlands' sky rift draws the Overworld sky into an offscreen target) must not have that
     * geometry land in the next target when the batch is drawn at the end of the frame.
     */
    public static void flushPending() {
        if (!RenderSystem.isOnRenderThread()) return;
        State s = st();
        if (s != null && s.frames != null && !s.frames.isEmpty()) flushBatch(s);
    }

    private static Deque<Frame> frames() {
        return st().frames;
    }

    private RenderContext() {}

    private static boolean lockRender() {
        return lockRender(false);
    }

    private static boolean lockRender(boolean force) {
        if (!RENDER_LOCK && !force) return false;
        CAPTURE_LOCK.lock();
        return true;
    }

    public static void beginGui(GuiGraphics gui) {
        boolean locked = lockRender();
        State s = st();
        if (s.frames.isEmpty()) legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator.mcc$get$instance().mcc$reset();
        // Isolate both the model-view pose and any surrounding legacy projection from this callback.
        beginMatrixScope(s, gui.pose());
        s.frames.push(new Frame(gui, gui.pose(), gui.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, gui.pose().last(), locked,
                KIND_WORLD, false, new int[1], true));
        resetColor(s);
    }

    public static void beginWorld(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        beginWorld(pose, buffers, light, overlay, KIND_WORLD);
    }

    /**
     * An item drawn by a legacy renderer: holds the capture lock even without {@code legacyconnector.renderLock}. Legacy item renderers and
     * block handlers share static state (CodeChickenLib's CCRenderState: colour, brightness, normals, the vertex buffer); a chunk
     * mesh thread capturing a handler at the same moment changed it under the item being drawn, so items turned white, black or dark
     * from one frame to the next (Thermal Expansion in slots, #293). The light the item is drawn with is also what
     * {@code OpenGlHelper.lastBrightnessX/Y} holds for the draw, nested in another legacy frame or not, and is restored afterwards.
     */
    /** An item renderer is drawing a flat (not block-like) slot icon, lit from the front; {@code front} is the slot's pose, null to end. */
    static void setFlatSlot(PoseStack.Pose front) {
        st().flatSlot = front;
    }

    public static void beginItem(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float[] saved = {legacyconnector.v1_7_10.net.minecraft.client.renderer.OpenGlHelper.lastBrightnessX,
                legacyconnector.v1_7_10.net.minecraft.client.renderer.OpenGlHelper.lastBrightnessY};
        boolean locked = lockRender(ITEM_LOCK);
        State s = st();
        if (s.frames.isEmpty()) legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator.mcc$get$instance().mcc$reset();
        legacyconnector.v1_7_10.net.minecraft.client.renderer.OpenGlHelper.lastBrightnessX = light & 0xFFFF;
        legacyconnector.v1_7_10.net.minecraft.client.renderer.OpenGlHelper.lastBrightnessY = (light >>> 16) & 0xFFFF;
        s.itemBrightness.push(saved);
        boolean isolated = !s.guiMatrices.isEmpty();
        if (isolated) beginMatrixScope(s, pose);
        s.frames.push(new Frame(null, pose, buffers, light, overlay, pose.last(), locked, KIND_WORLD, false, new int[1], isolated));
        resetColor(s);
    }

    /** Ends {@link #beginItem}. */
    public static void endItem() {
        State s = st();
        float[] saved = s.itemBrightness.isEmpty() ? null : s.itemBrightness.pop();
        try {
            end();
        } finally {
            if (saved != null) {
                legacyconnector.v1_7_10.net.minecraft.client.renderer.OpenGlHelper.lastBrightnessX = saved[0];
                legacyconnector.v1_7_10.net.minecraft.client.renderer.OpenGlHelper.lastBrightnessY = saved[1];
            }
        }
    }

    /** A world context for sky renderers ({@link #KIND_SKY}) or particles ({@link #KIND_PARTICLES}): see {@link #geometryBuffer}. */
    public static void beginWorld(PoseStack pose, MultiBufferSource buffers, int light, int overlay, int kind) {
        beginWorld(pose, buffers, light, overlay, kind, false);
    }

    /** Opt in when original multipass world rendering requires its precise depth and alpha-blend state. */
    public static void beginWorld(PoseStack pose, MultiBufferSource buffers, int light, int overlay, int kind, boolean exactDepthState) {
        boolean locked = lockRender();
        State s = st();
        if (s.frames.isEmpty()) {
            legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator.mcc$get$instance().mcc$reset();
            // 1.7.10's "last lightmap coordinates" (OpenGlHelper.lastBrightnessX/Y) always held the light of whatever was drawn last; renderers
            // that start with CCRenderState.pullLightmap() (CoFH's RenderUtils.preItemRender: Thermal Expansion's cells, tesseracts, dynamos
            // and lamps in slots) read it and drew black when it was never set.
            legacyconnector.v1_7_10.net.minecraft.client.renderer.OpenGlHelper.lastBrightnessX = light & 0xFFFF;
            legacyconnector.v1_7_10.net.minecraft.client.renderer.OpenGlHelper.lastBrightnessY = (light >>> 16) & 0xFFFF;
        }
        boolean isolated = !s.guiMatrices.isEmpty();
        if (isolated) beginMatrixScope(s, pose);
        s.frames.push(new Frame(null, pose, buffers, light, overlay, pose.last(), locked, kind, exactDepthState, new int[1], isolated));
        resetColor(s);
    }

    public static void end() {
        State s = st();
        Frame f = s.frames.pop();
        GuiMatrices guiMatrices = f.isolated ? s.guiMatrices.pop() : null;
        try {
            try {
                if (s.frames.isEmpty()) {
                    // Restore the projection while this frame's draw target is still current.
                    try {
                        s.frames.push(f);
                        try {
                            // A failing callback may leave geometry queued while its stencil is active.
                            // Draw it on this target before restoring the caller's stencil state.
                            try {
                                if (s.gl.saved(LegacyGlState.STENCIL) && gui(s) != null) flushBatch(s);
                            } finally {
                                resetMatrixModes(s);
                            }
                        } finally {
                            s.frames.pop();
                        }
                    } finally {
                        try {
                            legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator.mcc$get$instance().mcc$reset();
                        } finally {
                            try {
                                resetState();
                            } finally {
                                if (com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) {
                                    try {
                                        com.mojang.blaze3d.systems.RenderSystem.depthFunc(515);
                                    } finally {
                                        s.gl.restore();
                                    }
                                } else {
                                    s.gl.clear();
                                }
                            }
                        }
                    }
                }
                if (guiMatrices != null && !s.frames.isEmpty()) {
                    // Flush and restore a nested callback's projection on its own target.
                    s.frames.push(f);
                    try {
                        if (guiMatrices.projection == null && s.projection != null) endProjection(s);
                        else if (guiMatrices.projection != null && s.projection != null) setProjection(s, guiMatrices.projection);
                    } finally {
                        s.frames.pop();
                    }
                }
            } finally {
                if (guiMatrices != null) {
                    s.matrixMode = guiMatrices.mode;
                    s.projectionStack.clear();
                    for (int i = guiMatrices.projectionStack.size() - 1; i >= 0; i--) s.projectionStack.push(guiMatrices.projectionStack.get(i));
                    s.textureMatrix = guiMatrices.texture;
                    s.textureStack.clear();
                    for (int i = guiMatrices.textureStack.size() - 1; i >= 0; i--) s.textureStack.push(guiMatrices.textureStack.get(i));
                }
            }
        } finally {
            try {
                // open counts successful pushes owned by this frame. Unwind all of them, including after an exception.
                while (f.open[0] > 0 && !f.pose.clear() && f.pose.last() != f.base) {
                    f.pose.popPose();
                    f.open[0]--;
                }
                if (f.isolated && !f.pose.clear() && f.pose.last() == f.base) f.pose.popPose();
            } finally {
                try {
                    if (f.gui != null) f.gui.setColor(1, 1, 1, 1);
                    resetColor(s);
                } finally {
                    if (f.locked) CAPTURE_LOCK.unlock();
                }
            }
        }
    }

    /**
     * Starts capturing geometry instead of drawing it (a block rendered into a baked model). Positions come out in
     * the space of the emulated matrix stack, which starts as the identity.
     */
    public static Capture beginCapture() {
        CAPTURE_LOCK.lock();
        // a chunk-meshing thread draws into a Tessellator of its own (the render thread keeps the shared instance)
        if (!RenderSystem.isOnRenderThread()) legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator.mcc$bindThread();
        State s = st();
        PoseStack pose = new PoseStack();
        s.frames.push(new Frame(null, pose, null, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose.last(), true, KIND_WORLD));
        resetColor(s);
        Capture c = new Capture();
        s.capture = c;
        s.sheet = null;
        s.defaultSheet = null;
        s.atlasUvLeft = 0;
        return c;
    }

    /** Set once any capture had a default sheet: until then {@link #noteAtlasUv} costs nothing. */
    private static volatile boolean defaultSheets;

    /**
     * Minecraft 1.4.7: the block's own sprite sheet, which Forge bound before the chunk renderer called the block's renderer. A renderer that draws
     * raw sheet UVs with the Tessellator and binds nothing (Forestry's saplings: the tile of the tree's germling on /gfx/forestry/items/germlings.png)
     * has its quads mapped onto that sheet's cut tiles; quads whose UVs came from an atlas icon (the shim's RenderBlocks faces) are left alone.
     */
    public static void setDefaultSheet(String sheet) {
        if (sheet != null) defaultSheets = true;
        st().defaultSheet = sheet;
    }

    /** An atlas icon's UVs were read (TextureAtlasSprite): the next vertices (one quad) carry atlas UVs. */
    public static void noteAtlasUv() {
        if (!defaultSheets) return;
        State s = st();
        if (s.capture != null) s.atlasUvLeft = 4;
    }

    /**
     * Whether the vertex being added carries atlas UVs (an atlas icon's UVs were read for it), as {@link LegacyVertices} tags it: a block's
     * quads reach {@link #quad} only when its draw ends, so a per-quad flag read there would see only the last face's reads (Forestry's leaves
     * kept their texture on the bottom face only, the other faces' atlas UVs were taken as positions in the block's sheet).
     */
    static boolean takeAtlasUv() {
        if (!defaultSheets) return false;
        State s = st();
        if (s.atlasUvLeft <= 0) return false;
        s.atlasUvLeft--;
        return true;
    }

    private static boolean atlasUv(double[] v) {
        return v.length > LegacyVertices.ATLAS_UV && v[LegacyVertices.ATLAS_UV] != 0.0D;
    }

    public static void endCapture() {
        st().defaultSheet = null;
        st().capture = null;
        end();
    }

    public static boolean active() {
        return !frames().isEmpty();
    }

    /**
     * Before legacy code changes the real GL state: {@code what} is the capability (GL_DEPTH_TEST, GL_BLEND, GL_CULL_FACE,
     * GL_POLYGON_OFFSET_FILL, GL_COLOR_LOGIC_OP, GL_SCISSOR_TEST) or GL_DEPTH_WRITEMASK, GL_COLOR_WRITEMASK, GL_BLEND_SRC,
     * GL_DEPTH_FUNC or GL_BLEND_EQUATION. The value found is put back when the outermost context ends; outside a context nothing is saved.
     */
    public static void mcc$beforeGlChange(int what) {
        State s = st();
        if (s.frames.isEmpty()) return;
        int part = switch (what) {
            case 2929 -> LegacyGlState.DEPTH_TEST;
            case 3042 -> LegacyGlState.BLEND;
            case 2884 -> LegacyGlState.CULL;
            case 32823 -> LegacyGlState.POLYGON_OFFSET;
            case 3058 -> LegacyGlState.LOGIC_OP;
            case 3089 -> LegacyGlState.SCISSOR;
            case 2960 -> LegacyGlState.STENCIL;
            case 0x0B72 -> LegacyGlState.DEPTH_MASK;
            case 0x0C23 -> LegacyGlState.COLOR_MASK;
            case 0x0BE1 -> LegacyGlState.BLEND_FUNC;
            case 0x0B74 -> LegacyGlState.DEPTH_FUNC;
            case 0x8009 -> LegacyGlState.BLEND_EQUATION;
            case 0x0B45 -> LegacyGlState.CULL_FACE; // GL_CULL_FACE_MODE
            case 0x0B46 -> LegacyGlState.FRONT_FACE;
            default -> 0;
        };
        if (part == 0) return;
        if (LegacyGlState.keptByRenderTypes(part)) drawPendingWorldBatch(s);
        s.gl.save(part);
    }

    /**
     * Draws what the world's shared buffer still holds before a real GL state change that render types do not set themselves. A modern
     * block entity or entity batch stays pending until another render type is asked for; asked for by legacy code (a block highlight's lines
     * after glDepthMask(false)) it was drawn with that code's state: chests with their own render type lost their depth writes and looked
     * inside out for as long as a duct attachment was held. Legacy GL drew immediately, so what came before keeps the old state.
     */
    private static void drawPendingWorldBatch(State s) {
        if (!RenderSystem.isOnRenderThread() || gui(s) != null) return;
        MultiBufferSource.BufferSource source = batched(s.frames.peek().buffers);
        if (source != null) {
            s.drawBuffer = null;
            s.lineBuffer = null;
            source.endLastBatch();
        }
    }

    public static GuiGraphics gui() {
        Frame f = frames().peek();
        return f == null ? null : f.gui;
    }

    static GuiGraphics gui(State s) {
        Frame f = s.frames.peek();
        return f == null ? null : f.gui;
    }

    public static PoseStack pose() {
        Frame f = frames().peek();
        return f == null ? null : f.pose;
    }

    /**
     * glGetFloat(GL_MODELVIEW_MATRIX): in 1.7.10 the matrix includes the camera rotation, the modern entity pose does not (it lives in
     * the render system's model-view). Legacy code that divides two reads (a scale ratio taken from a matrix element) got 0/0 without it.
     * Under a legacy projection the camera is already folded into the pose.
     */
    public static void readModelView(java.nio.FloatBuffer out) {
        PoseStack p = pose();
        if (p == null) return;
        org.joml.Matrix4f m = new org.joml.Matrix4f(p.last().pose());
        State s = st();
        if (s.projection == null && RenderSystem.isOnRenderThread()) m.mulLocal(RenderSystem.getModelViewMatrix());
        // GL's matrices come out of float sin/cos, so a rotation by a multiple of 90 degrees leaves an element like -8.7e-8, never an exact 0. Legacy
        // code that derives a scale from the ratio of two reads of one element (m[8] before/after a pre-render callback) works on that noise; with an
        // exact 0 it divides 0/0 and gets NaN. Emulate the noise on the elements such ratios use, proportional to the column length so the ratio is the scale.
        float c0 = (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
        float c1 = (float) Math.sqrt(m.m10() * m.m10() + m.m11() * m.m11() + m.m12() * m.m12());
        float c2 = (float) Math.sqrt(m.m20() * m.m20() + m.m21() * m.m21() + m.m22() * m.m22());
        if (Math.abs(m.m00()) < c0 * 1e-6f) m.m00(m.m00() + c0 * 1.2e-7f);
        if (Math.abs(m.m11()) < c1 * 1e-6f) m.m11(m.m11() + c1 * 1.2e-7f);
        if (Math.abs(m.m20()) < c2 * 1e-6f) m.m20(m.m20() + c2 * 1.2e-7f);
        m.get(out.position(), out);
    }

    /** glLoadMatrix of a matrix read with {@link #readModelView}: strips the camera part again. */
    public static void loadModelViewMatrix(org.joml.Matrix4f m) {
        State s = st();
        if (s.matrixMode == GL_MODELVIEW && s.projection == null && pose(s) != null && RenderSystem.isOnRenderThread()) {
            org.joml.Matrix4f v = new org.joml.Matrix4f(RenderSystem.getModelViewMatrix());
            if (Math.abs(v.determinant()) > 1e-6f) {
                pose(s).last().pose().set(v.invert().mul(m));
                pose(s).last().normal().identity();
                return;
            }
        }
        loadMatrix(m);
    }

    private static PoseStack pose(State s) {
        Frame f = s.frames.peek();
        return f == null ? null : f.pose;
    }

    public static MultiBufferSource buffers() {
        return buffers(st());
    }

    private static MultiBufferSource buffers(State s) {
        Frame f = s.frames.peek();
        if (f != null) return f.buffers;
        return Minecraft.getInstance().renderBuffers().bufferSource();
    }

    public static int light() {
        Frame f = frames().peek();
        return f == null ? LightTexture.FULL_BRIGHT : f.light;
    }

    public static int overlay() {
        Frame f = frames().peek();
        return f == null ? OverlayTexture.NO_OVERLAY : f.overlay;
    }

    /** This thread's glBegin/glEnd vertices (GL11's immediate mode). */
    public static LegacyVertices immediate() {
        return st().immediate;
    }

    /** {@code glPolygonMode(..., GL_LINE)} on this thread. */
    public static boolean lineMode() {
        return st().lineMode;
    }

    public static void setLineMode(boolean on) {
        st().lineMode = on;
    }

    // ------------------------------------------------------------------ texture and color

    private static final java.util.Set<ResourceLocation> CHECKED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Logs (once) a texture a legacy renderer binds that no resource pack has: it draws as the missing texture. */
    private static void checkExists(ResourceLocation rl) {
        if (CHECKED.contains(rl) || !CHECKED.add(rl) || rl.getPath().startsWith("textures/atlas/") || rl.getPath().startsWith("dynamic/")) return;
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.getResourceManager().getResource(rl).isEmpty() && mc.getTextureManager().getTexture(rl, null) == null) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Textures").warn("A legacy renderer binds the texture {}, which does not exist", rl);
            }
        } catch (RuntimeException | LinkageError e) {
            // not checkable now
        }
    }

    public static void bindTexture(ResourceLocation rl) {
        // the resources being reloaded are not visible yet while the pack is built (mods bind textures in TextureStitchEvent.Pre)
        if (org.kylepitcock.legacyconnector.core.pack.GeneratedPack.building()) return;
        // the vanilla sheets 1.20.2 split into sprites, composed the first time they are bound by any path (1.12's GuiUtils binds the button
        // sheet here directly: Techguns' redstone and security buttons drew the missing texture as their frame)
        if (rl != null && "minecraft".equals(rl.getNamespace())) {
            if (rl.equals(LegacyWidgets.LOCATION)) LegacyWidgets.ensure();
            else if (rl.equals(LegacyCreativeTabs.LOCATION)) LegacyCreativeTabs.ensure();
            else if (rl.equals(LegacyIcons.LOCATION)) LegacyIcons.ensure();
        }
        checkExists(rl);
        State st = st();
        st.texture = rl;
        st.sheet = null;
        if(st.capture!=null)return;
        RenderSystem.setShaderTexture(0, rl);
    }

    /**
     * Makes the texture legacy code bound (a binding that only lives in this context, see {@link #bindTexture}) the real GL
     * 2D binding, for GL calls that change the bound texture itself: glCopyTexSubImage2D (a legacy title screen that blurs its panorama
     * through one) acts on whatever GL has bound, which is otherwise texture 0 or a texture the modern renderer used last.
     */
    public static net.minecraft.client.renderer.texture.AbstractTexture bindCurrentTextureToGl() {
        State st = st();
        if (st.texture == null || st.texture == UNKNOWN_TEXTURE) return null;
        var manager = Minecraft.getInstance().getTextureManager();
        if (manager == null) return null;
        var tex = manager.getTexture(st.texture);
        if (tex != null) com.mojang.blaze3d.platform.GlStateManager._bindTexture(tex.getId());
        return tex;
    }

    /** Minecraft 1.4.7: the sprite sheet path ({@code /eloraam/base/base1.png}) just bound, whose tiles the pack cut into the atlas (see IsbrhQuads). */
    /** Whether this thread is capturing a block's geometry into a model. */
    public static boolean capturing() {
        return st().capture != null;
    }

    /** The 1.4.7 sprite sheet path last bound by string, or null. */
    public static String sheet() {
        return st().sheet;
    }

    /** Whether quads drawn now have their UVs read as positions in {@link #sheet()} and mapped onto the cut tiles (see {@code quad}). */
    public static boolean sheetMapped() {
        State s = st();
        return s.capture == null && s.sheet != null && net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS.equals(s.texture) && has147Mods();
    }

    public static void setSheet(String path) {
        st().sheet = path;
    }

    public static ResourceLocation texture() {
        return st().texture;
    }

    /**
     * GL id of the texture legacy code bound last (what glGetInteger(GL_TEXTURE_BINDING_2D) answered in 1.7.10), 0 when none is known. The id is
     * remembered so that binding it back by id returns to this very location.
     */
    public static int currentTextureGlId() {
        ResourceLocation rl = st().texture;
        if (rl == null) return 0;
        try {
            int id = net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(rl).getId();
            if (id > 0) RawGlTextures.remember(id, rl);
            return id;
        } catch (RuntimeException | LinkageError e) {
            return 0;
        }
    }

    /** glColor4f: components are clamped to [0, 1] as GL did (Thaumcraft's crystals pass 255 / 220; unclamped they wrapped dark). */
    public static void color(float red, float green, float blue, float alpha) {
        red = Math.max(0.0F, Math.min(1.0F, red));
        green = Math.max(0.0F, Math.min(1.0F, green));
        blue = Math.max(0.0F, Math.min(1.0F, blue));
        alpha = Math.max(0.0F, Math.min(1.0F, alpha));
        State s = st();
        if (s.bakeColor == 1) s.bakeColor = 2;
        s.r = red;
        s.g = green;
        s.b = blue;
        s.a = alpha;
        GuiGraphics gui = gui(s);
        if (gui != null) gui.setColor(red, green, blue, alpha);
    }

    /** glGetFloat(GL_CURRENT_COLOR): the colour the legacy code last set (a model that multiplies its own colour by the current one reads it). */
    public static void currentColor(java.nio.FloatBuffer out) {
        State s = st();
        s.bakeColorDep |= s.bakeColor == 1;
        int p = out.position();
        if (out.remaining() < 4) return;
        out.put(p, s.r).put(p + 1, s.g).put(p + 2, s.b).put(p + 3, s.a);
    }

    private static void resetColor(State s) {
        s.r = s.g = s.b = s.a = 1;
    }

    /** glEnable/glDisable(GL_TEXTURE_2D) as the legacy code left it. */
    public static boolean texture2dEnabled() {
        return st().texture2d;
    }

    public static int argb() {
        return argb(st());
    }

    static int argb(State s) {
        if (s.bakeColor == 1) s.bakeColorDep = true;
        return argbQuiet(s);
    }

    /** The current colour without noting that a baked list read it (a draw takes it only for corners without a colour of their own: {@link #color(State, double[])}). */
    static int argbQuiet(State s) {
        return ((int) (s.a * 255) & 255) << 24 | ((int) (s.r * 255) & 255) << 16 | ((int) (s.g * 255) & 255) << 8 | ((int) (s.b * 255) & 255);
    }

    // ------------------------------------------------------------------ emulated GL state and raw geometry

    public static void setTexture2d(boolean on) {
        st().texture2d = on;
    }

    // Texture units. 1.7.10 drew with two: GL_TEXTURE0 (the bound texture) and GL_TEXTURE1 (the lightmap), and legacy code
    // selects one with OpenGlHelper.setActiveTexture / GL13.glActiveTexture before switching GL_TEXTURE_2D or binding. The
    // vanilla idiom (EntityRenderer.disableLightmap, DragonAPI's ReikaRenderHelper.disableEntityLighting) is "lightmap unit,
    // glDisable(GL_TEXTURE_2D), default unit": full-bright drawing. Without units it switched texturing off on the main
    // texture, and ChromatiCraft's Crystal Pylon halo (atlas sprite, additive) drew as an untextured opaque white square.

    /** glActiveTexture(GL_TEXTURE0 + n): later GL_TEXTURE_2D switches and binds apply to that unit. */
    public static void setActiveTexture(int unit) {
        st().activeUnit = Math.max(0, Math.min(31, unit - 33984)); // GL_TEXTURE0
    }

    /** Whether the active unit is the main texture's (binds and GL_TEXTURE_2D act on the drawn texture). */
    public static boolean onDefaultTextureUnit() {
        return st().activeUnit == 0;
    }

    /** GL_TEXTURE_2D switched on the active unit: the main texture on unit 0, the lightmap on unit 1, ignored elsewhere. */
    public static void setUnitTexture2d(boolean on) {
        State s = st();
        if (s.activeUnit == 0) s.texture2d = on;
        else if (s.activeUnit == 1) s.lightmap = on;
    }

    /**
     * The lightmap unit off, as 1.7.10's EntityRenderer left it for the block outline and RenderWorldLastEvent
     * ({@code disableLightmap} runs before both): Tessellator.setBrightness and the light of a lit draw have no effect there, so
     * overlays such as Thaumcraft's aspect icons (setBrightness(220) over an aura node) stay at full brightness.
     */
    public static void disableLightmap() {
        State s = st();
        s.lightmap = false;
        s.lighting = false; // RenderHelper.disableStandardItemLighting ran there too
    }

    /** glIsEnabled(GL_TEXTURE_2D) for the active unit. */
    public static boolean unitTexture2d() {
        State s = st();
        return s.activeUnit == 0 ? s.texture2d : s.activeUnit == 1 && s.lightmap;
    }

    public static void setBlend(boolean on) {
        State s = st();
        if (on == s.blend) return;
        if (gui(s) != null && (s.blendSrc != 770 || s.blendDst != 771)) flushBatch(s);
        s.blend = on;
    }

    public static void setCull(boolean on) {
        st().cull = on;
    }

    static boolean cull() {
        return st().cull;
    }

    /**
     * Flushes a screen's batched geometry and puts the emulated depth test back: modern render types switch depth testing
     * on while they draw, and a legacy screen that runs with it off (1.7.10's default) must stay that way. Blending is put
     * back too: the render types switch it off when done, and a blit after them lost its alpha (Thaumonomicon tab shadows
     * drew solid black).
     */
    public static void mcc$flushGui(GuiGraphics gui) {
        State s = st();
        gui.flush();
        if (!s.frames.isEmpty()) {
            s.gl.save(LegacyGlState.DEPTH_TEST);
            s.gl.save(LegacyGlState.DEPTH_MASK);
            s.gl.save(LegacyGlState.DEPTH_FUNC);
        }
        if (!s.legacyDepthTest) {
            com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
            org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
        } else {
            com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        }
        // the render types just drawn put the depth function and writes back to theirs: the immediate draw that follows (a blit)
        // runs with the legacy ones (the Thaumonomicon draws its map tiles with GL_GEQUAL; with LEQUAL they failed against the backdrop)
        com.mojang.blaze3d.systems.RenderSystem.depthFunc(s.depthFunc);
        com.mojang.blaze3d.systems.RenderSystem.depthMask(s.depthWrite);
        if (s.blend) {
            if (!s.frames.isEmpty()) {
                s.gl.save(LegacyGlState.BLEND);
                s.gl.save(LegacyGlState.BLEND_FUNC);
            }
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.blendFunc(s.blendSrc, s.blendDst);
        }
    }

    public static boolean depthTest() {
        return st().depthTest;
    }

    /**
     * A screen's legacy code switched the depth test off (glDisable(GL_DEPTH_TEST)): what it draws next goes over everything drawn before,
     * items included. The modern GUI fill and text types depth test whatever the GL state says, so those draws need the no-depth type:
     * Applied Energistics' terminal counts and Forestry's tooltips lay behind the item icons (#359, #382).
     */
    public static boolean mcc$guiDepthOff() {
        State s = st();
        return gui(s) != null && !s.depthTest;
    }

    /** gui.fill, over everything already drawn when the legacy code runs without depth testing. */
    public static void mcc$fill(GuiGraphics gui, int x1, int y1, int x2, int y2, int color) {
        if (mcc$guiDepthOff()) gui.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), x1, y1, x2, y2, color);
        else gui.fill(x1, y1, x2, y2, color);
    }

    /** gui.drawString (same return value), see-through when the legacy code runs without depth testing. */
    public static int mcc$drawString(GuiGraphics gui, net.minecraft.client.gui.Font font, String text, int x, int y, int argb, boolean shadow) {
        if (!mcc$guiDepthOff()) return gui.drawString(font, text, x, y, argb, shadow);
        int end = font.drawInBatch(text, x, y, argb, shadow, gui.pose().last().pose(), gui.bufferSource(),
                net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, 0, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
        gui.flush();
        return end;
    }

    /** gui.drawString of a visual-order text (same return value), see-through when the legacy code runs without depth testing. */
    public static int mcc$drawString(GuiGraphics gui, net.minecraft.client.gui.Font font, net.minecraft.util.FormattedCharSequence text, float x, float y,
            int argb, boolean shadow) {
        if (!mcc$guiDepthOff()) return gui.drawString(font, text, x, y, argb, shadow);
        int end = font.drawInBatch(text, x, y, argb, shadow, gui.pose().last().pose(), gui.bufferSource(),
                net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, 0, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
        gui.flush();
        return end;
    }

    /** gui.drawString of a plain text at float coordinates, see-through when the legacy code runs without depth testing. */
    public static int mcc$drawString(GuiGraphics gui, net.minecraft.client.gui.Font font, String text, float x, float y, int argb, boolean shadow) {
        if (!mcc$guiDepthOff()) return gui.drawString(font, text, x, y, argb, shadow);
        int end = font.drawInBatch(text, x, y, argb, shadow, gui.pose().last().pose(), gui.bufferSource(),
                net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, 0, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
        gui.flush();
        return end;
    }

    /**
     * The depth state a legacy screen starts with, as 1.7.10's EntityRenderer handed it to drawScreen: a cleared depth buffer (the held
     * item's depth must not keep the backdrop off it) and the depth test on with GL_LEQUAL and depth writes. Screens rely on it: the
     * achievement-style maps (vanilla's, the Thaumonomicon's) draw the backdrop at z=0, their map tiles behind it at z=-200 with GL_GEQUAL
     * (so tiles write depth only inside the map), then the connection lines and nodes with GL_LEQUAL, which clips them to the map; with
     * the test off nothing wrote depth and the lines ran out of the book frame over the whole screen.
     */
    public static void mcc$beginScreenDepth() {
        State s = st();
        com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, net.minecraft.client.Minecraft.ON_OSX);
        s.legacyDepthTest = true;
        s.depthTest = true;
        s.depthFunc = 515; // GL_LEQUAL
        s.depthWrite = true;
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_DEPTH_TEST); // the state cache can be out of step with GL
        com.mojang.blaze3d.systems.RenderSystem.depthFunc(515);
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
    }

    /**
     * The depth test legacy code has asked for, as the real GL state immediate draws (blits) run with: a legacy screen starts
     * with it off as in 1.7.10, while batched legacy geometry keeps the depth-tested GUI types it always drew with.
     */
    public static boolean mcc$legacyDepthTest() {
        return st().legacyDepthTest;
    }

    public static void mcc$setLegacyDepthTest(boolean on) {
        st().legacyDepthTest = on;
    }

    public static void setDepthTest(boolean on) {
        State s = st();
        s.legacyDepthTest = on;
        s.depthTest = on;
    }

    /** glBlendFuncSeparate: the alpha channel takes its own factors (the sky rift of The Betweenlands carves a mask into a target's alpha). */
    public static void setBlendFunc(int src, int dst, int srcA, int dstA) {
        State s = st();
        boolean same = srcA == src && dstA == dst || src == 770 && dst == 771 && srcA == 1 && dstA == 0;
        int a = same ? -1 : srcA, b = same ? -1 : dstA;
        if (a != s.blendSrcA || b != s.blendDstA) {
            if (s.blend && gui(s) != null) flushBatch(s);
            s.blendSrcA = a;
            s.blendDstA = b;
            // the colour pair below may be unchanged: force the update, the two pairs make one state
            s.blendSrc = -2;
        }
        setBlendFunc(src, dst, true);
    }

    public static void setBlendFunc(int src, int dst) {
        setBlendFunc(src, dst, false);
    }

    private static void setBlendFunc(int src, int dst, boolean keepAlpha) {
        State s = st();
        if (!keepAlpha) {
            if (s.blendSrcA >= 0) s.blendSrc = -2;
            s.blendSrcA = -1;
            s.blendDstA = -1;
        }
        if (src == s.blendSrc && dst == s.blendDst) return;
        // what a screen batched was drawn with the previous function (the function travels with the render type, see stated)
        if (s.blend && gui(s) != null) flushBatch(s);
        s.blendSrc = src;
        s.blendDst = dst;
        // GL_ONE; with the default constant colour (0) one minus that constant is one too (Advanced Lightsabers' blade glow and lightning)
        s.additive = dst == 1 || dst == 32770 || dst == 32772;
        s.additiveAlpha = s.additive && src == 770; // GL_SRC_ALPHA
    }

    public static int blendSrc() {
        return st().blendSrc;
    }

    public static int blendDst() {
        return st().blendDst;
    }

    public static void setLineWidth(float width) {
        st().lineWidth = width;
        if (RenderSystem.isOnRenderThread()) RenderSystem.lineWidth(width);
    }

    public static void setLighting(boolean on) {
        st().lighting = on;
    }

    /** The legacy GL_LIGHTING state, including screen renderers that deliberately disable item shading. */
    public static boolean isLightingEnabled() {
        return st().lighting;
    }

    /** Light set through OpenGlHelper.setLightmapTextureCoords / Tessellator.setBrightness (-1 = context light). */
    public static void setForcedLight(int packed) {
        st().forcedLight = packed;
    }

    public static int vertexLight() {
        return vertexLight(st());
    }

    static int vertexLight(State s) {
        if (!s.lightmap) return LightTexture.FULL_BRIGHT;
        if (s.forcedLight >= 0) return s.forcedLight;
        Frame f = s.frames.peek();
        return f == null ? LightTexture.FULL_BRIGHT : f.light;
    }

    /** Buffer for raw legacy geometry (Tessellator, glBegin), chosen from the emulated texture and blend state. */
    public static VertexConsumer geometryBuffer() {
        return geometryBuffer(st());
    }

    /**
     * Geometry a screen draws into the depth buffer only (colour writes off, depth writes on): a clip frame as OpenComputers' manual
     * and JourneyMap's minimap draw. When the legacy alpha test is disabled the full primitive must write depth even for transparent
     * texels; when it uses the usual vanilla alpha cutoff, the bound texture determines which fragments enter the depth buffer.
     */
    private static boolean depthOnlyMask(State s) {
        return s.colorWrite == 0 && s.depthWrite && s.depthTest && gui(s) != null;
    }

    // The dedicated shader implements the common 1.12 GL_GREATER, 0.1 alpha test.
    // Other comparisons still use the old untextured fallback until they have a matching shader.
    private static boolean texturedDepthMask(State s) {
        return LegacyDepthMaskShader.available() && depthOnlyMask(s) && s.texture2d && s.alphaTest && s.alphaFunc == 516
                && Math.abs(s.alphaRef - 0.1f) < 0.00001f;
    }

    public static void setAlphaTest(boolean enabled) {
        State s = st();
        if (s.alphaTest == enabled) return;
        if (gui(s) != null) flushBatch(s);
        s.alphaTest = enabled;
    }

    public static void setAlphaFunc(int func, float ref) {
        State s = st();
        if (s.alphaFunc == func && s.alphaRef == ref) return;
        if (gui(s) != null) flushBatch(s);
        s.alphaFunc = func;
        s.alphaRef = Math.max(0.0f, Math.min(1.0f, ref));
    }

    private static VertexConsumer geometryBuffer(State s) {
        boolean gui = gui(s) != null;
        if (depthOnlyMask(s)) return buffers(s).getBuffer(stated(s, texturedDepthMask(s)
                ? LegacyRenderTypes.guiDepthMask(s.texture) : RenderType.debugQuads()));
        ResourceLocation texture = s.texture;
        MultiBufferSource buffers = buffers(s);
        if (!gui && IrisState.compatPack()) {
            VertexConsumer shaderPack = shaderPackBuffer(s, buffers, texture);
            if (shaderPack != null) return shaderPack;
        }
        // Legacy sky geometry (a mod's sky renderer: End-style sky cubes, void/horizon boxes, celestials) never wrote depth in 1.7.10
        // (renderSky ran with glDepthMask(false)) and is unlit. The object types below write depth: a sky cube of radius 100 then hid
        // all terrain beyond 100 blocks (Mystcraft's End-sky ages looked like a small box). Same as the shader-pack path.
        if (!gui && !s.additive) {
            Frame skyFrame = s.frames.peek();
            if (skyFrame != null && skyFrame.kind == KIND_SKY) {
                return buffers.getBuffer(stated(s, s.texture2d ? LegacyRenderTypes.skyTextured(texture, s.blend) : LegacyRenderTypes.skyUntextured()));
            }
        }
        if (gui && s.additive && s.texture2d) return buffers.getBuffer(stated(s, LegacyRenderTypes.guiAdditive(texture)));
        // a screen drawing with GL lighting off (Thaumcraft's aspect icons): the lit entity shader dimmed it
        // and a flat screen quad without a normal of its own, lighting or not: GUI item lighting left on by drawing items (the
        // Thaumonomicon's frame after its research icons) made the lit shader draw it black
        if (gui && (!s.lighting || s.flatGuiQuad) && s.texture2d && s.depthTest) return buffers.getBuffer(stated(s, LegacyRenderTypes.guiUnlit(texture)));
        // Match the unlit GUI path with depth disabled as well, while preserving the blend mode and existing additive paths.
        if (gui && (!s.lighting || s.flatGuiQuad) && s.texture2d && !s.depthTest && !s.additive)
            return buffers.getBuffer(stated(s, LegacyRenderTypes.guiUnlitNoDepth(texture, s.blend)));
        if (s.blend && s.additiveAlpha && s.texture2d) return buffers.getBuffer(stated(s, LegacyRenderTypes.additiveAlpha(texture, s.depthTest)));
        if (!s.depthTest && !s.additive) {
            if (!s.texture2d) return buffers.getBuffer(stated(s, LegacyRenderTypes.untexturedNoDepth()));
            if (s.blend && !s.lighting && !s.lightmap) return buffers.getBuffer(stated(s, LegacyRenderTypes.translucentUnlitNoDepth(texture)));
            return buffers.getBuffer(stated(s, s.blend ? LegacyRenderTypes.translucentNoDepth(texture) : LegacyRenderTypes.cutoutNoDepth(texture)));
        }
        if (!s.texture2d) return buffers.getBuffer(stated(s, s.additive ? RenderType.lightning() : RenderType.debugQuads()));
        if (s.additive) return buffers.getBuffer(stated(s, LegacyRenderTypes.additiveCutout(texture)));
        if (s.blend) return buffers.getBuffer(stated(s, s.cull ? RenderType.entityTranslucentCull(texture) : RenderType.entityTranslucent(texture)));
        return buffers.getBuffer(stated(s, s.cull ? RenderType.entityCutout(texture) : RenderType.entityCutoutNoCull(texture)));
    }

    /**
     * World geometry while an Iris shader pack is in use ({@code render.irisCompat}), or null for the normal choice. In the shadow
     * pass (legacy tile entity and entity renderers run again, drawn from the sun) geometry drawn without a depth test (overlays
     * through walls) and additive light (glows, beams, halos) is left out: it is no surface, and in the shadow map it cast
     * shadows over everything. Sky renderers draw with the sky shaders, particles with the particle shader and additive light
     * with the beacon beam shader, which Iris maps to the gbuffers programs a pack has for them (see LegacyRenderTypes).
     */
    private static VertexConsumer shaderPackBuffer(State s, MultiBufferSource buffers, ResourceLocation texture) {
        if (IrisState.compatShadowPass() && (!s.depthTest || s.additive)) return DISCARD;
        Frame f = s.frames.peek();
        int kind = f == null ? KIND_WORLD : f.kind;
        if (kind == KIND_SKY) {
            return buffers.getBuffer(stated(s, s.texture2d ? LegacyRenderTypes.skyTextured(texture, s.blend) : LegacyRenderTypes.skyUntextured()));
        }
        if (s.texture2d && s.additive) {
            boolean alphaWeighted = s.blend && s.additiveAlpha;
            // as the normal choice: GL_SRC_ALPHA, GL_ONE keeps the legacy depth test, GL_ONE, GL_ONE (the eyes type) always tests
            return buffers.getBuffer(stated(s, LegacyRenderTypes.glow(texture, alphaWeighted, !alphaWeighted || s.depthTest)));
        }
        if (kind == KIND_PARTICLES && s.texture2d && s.depthTest) return buffers.getBuffer(stated(s, LegacyRenderTypes.particle(texture, s.blend)));
        return null;
    }

    // Depth function, depth writes and colour writes. Batched legacy geometry draws through modern render types, which set
    // their own (LEQUAL, both writes on) when the batch is drawn, so a screen that masks with the depth buffer lost the mask:
    // JourneyMap draws its minimap shape into depth only (colour writes off) and then the map with GL_GREATER, and the map
    // covered the screen around the minimap instead. In a screen the legacy values travel with the render type, and a
    // change or a depth clear first draws what was batched under the previous state.

    private record Stated(RenderType base, int depthFunc, boolean depthWrite, int colorWrite, int blendSrc, int blendDst, int blendSrcA, int blendDstA) {}
    private static final java.util.Map<Stated, RenderType> STATED = new java.util.concurrent.ConcurrentHashMap<>();

    public static void setDepthFunc(int func) {
        State s = st();
        if (func == s.depthFunc) return;
        Frame frame=s.frames.peek();
        // An EQUAL overlay needs the body in depth first, even when its texture uses a fixed buffer.
        if (gui(s) != null || frame!=null&&frame.exactDepthState || itemMask(s, func)) flushBatch(s);
        s.depthFunc = func;
    }

    public static void setDepthWrite(boolean on) {
        State s = st();
        if (on == s.depthWrite) return;
        Frame frame = s.frames.peek();
        if (gui(s) != null || frame != null && frame.exactDepthState || itemMask(s, s.depthFunc)) flushBatch(s);
        s.depthWrite = on;
    }

    /**
     * An item renderer's depth mask: it draws a cut-out shape and then fills it with {@code GL_EQUAL} (CoFH's {@code renderMask}: florbs,
     * fluid containers). Without the legacy depth function the fill covered the whole slot as a square.
     */
    private static boolean itemMask(State s, int func) {
        return !s.itemBrightness.isEmpty() && (func == 514 || s.depthFunc == 514);
    }

    public static void setColorWrite(boolean r, boolean g, boolean b, boolean a) {
        State s = st();
        int bits = (r ? 1 : 0) | (g ? 2 : 0) | (b ? 4 : 0) | (a ? 8 : 0);
        if (bits == s.colorWrite) return;
        if (gui(s) != null) flushBatch(s);
        s.colorWrite = bits;
    }

    /** Before a legacy glClear: what a screen batched was drawn before the clear in 1.7.10. */
    public static void beforeClear() {
        State s = st();
        if (gui(s) != null && RenderSystem.isOnRenderThread()) flushBatch(s);
    }

    /** Force the host stencil cache to the requested values despite its 1.21.1 argument-comparison bug. */
    public static void mcc$stencilFunc(int func, int ref, int mask) {
        if (func >= 512 && func <= 519) {
            // Both are valid comparison functions. The alternating function makes the final cache update unavoidable.
            com.mojang.blaze3d.platform.GlStateManager._stencilFunc(func ^ 1, ref, mask);
            com.mojang.blaze3d.platform.GlStateManager._stencilFunc(func, ref, mask);
        }
        org.lwjgl.opengl.GL11.glStencilFunc(func, ref, mask);
    }

    /**
     * The render type, drawing with the legacy depth function and write masks when a screen changed them, and with the legacy
     * blend function wherever blending is on with one other than alpha blending: the types only know alpha blending and
     * additive light, so DragonAPI's other modes drew as alpha blending. ChromatiCraft draws its glows, halos and rune icons
     * (Crystal Repeater and the other network tiles, in the world and as items in slots) with BlendMode.ADDITIVEDARK,
     * glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_COLOR), on textures with an opaque black background: black adds nothing there,
     * alpha blended it covered the slot and its neighbours with black squares and starbursts.
     */
    private static RenderType stated(State s, RenderType base) {
        Frame frame=s.frames.peek();boolean exactDepthState=frame!=null&&frame.exactDepthState;
        // Untextured world glows (AM2's lectern rays) must not occlude geometry behind their transparent edges.
        boolean depthState = (gui(s) != null || exactDepthState || itemMask(s, s.depthFunc)) && !(s.depthFunc == 515 && s.depthWrite && s.colorWrite == 0xF)
                || s.blend && !s.depthWrite;
        boolean blendState = s.blend && (exactDepthState || s.blendSrc != 770 || s.blendDst != 771 || s.blendSrcA >= 0);
        if (!depthState && !blendState) return base;
        // -1: the part is not carried, the base type's own state stays (a translucent type's depth writes are off)
        Stated key = new Stated(base, depthState ? s.depthFunc : -1, !depthState || s.depthWrite, depthState ? s.colorWrite : 0xF,
                blendState ? s.blendSrc : -1, blendState ? s.blendDst : -1, blendState ? s.blendSrcA : -1, blendState ? s.blendDstA : -1);
        RenderType known = STATED.get(key);
        if (known != null) return known;
        return STATED.computeIfAbsent(key, k -> withBatchingClass(base, new RenderType(
                base + (k.depthFunc() < 0 ? "" : "/legacy_depth_" + k.depthFunc() + (k.depthWrite() ? "w" : "") + "_c" + k.colorWrite())
                        + (k.blendSrc() < 0 ? "" : "/legacy_blend_" + k.blendSrc() + "_" + k.blendDst()), base.format(), base.mode(),
                base.bufferSize(), base.affectsCrumbling(), base.sortOnUpload(), () -> {
                    base.setupRenderState();
                    if (k.depthFunc() >= 0) {
                        RenderSystem.depthFunc(k.depthFunc());
                        RenderSystem.depthMask(k.depthWrite());
                        RenderSystem.colorMask((k.colorWrite() & 1) != 0, (k.colorWrite() & 2) != 0, (k.colorWrite() & 4) != 0, (k.colorWrite() & 8) != 0);
                    }
                    if (k.blendSrc() >= 0) {
                        RenderSystem.enableBlend();
                        if (k.blendSrcA() >= 0) RenderSystem.blendFuncSeparate(k.blendSrc(), k.blendDst(), k.blendSrcA(), k.blendDstA());
                        else RenderSystem.blendFunc(k.blendSrc(), k.blendDst());
                    }
                }, () -> {
                    base.clearRenderState();
                    if (k.depthFunc() >= 0) {
                        RenderSystem.depthFunc(515);
                        RenderSystem.depthMask(true);
                        RenderSystem.colorMask(true, true, true, true);
                    }
                    if (k.blendSrc() >= 0) {
                        RenderSystem.disableBlend();
                        RenderSystem.defaultBlendFunc();
                    }
                }) {}));
    }

    /** A wrapper is drawn when Iris's batched rendering would draw the type it wraps (see LegacyRenderTypes.batchingClass). */
    private static RenderType withBatchingClass(RenderType base, RenderType wrapper) {
        IrisState.copyBatchingClass(base, wrapper);
        return wrapper;
    }

    /** Whether the current geometry buffer takes the full entity vertex format (uv, overlay, light, normal). */
    public static boolean geometryHasEntityFormat() {
        State s = st();
        return s.texture2d && (!depthOnlyMask(s) || texturedDepthMask(s));
    }

    /** Quads handed to quad() on this thread so far (diagnostics: did a legacy renderer draw anything). */
    public static long quadCount() {
        return st().quadCount;
    }

    /** Diagnostics: min x,y,z / max x,y,z of the quads this thread draws while non-null. */
    public static double[] bounds() {
        return st().bounds;
    }

    public static void setBounds(double[] bounds) {
        st().bounds = bounds;
    }

    /** Set while LegacyVertices emits a screen quad the legacy code gave no normal (see geometryBuffer). */
    static void setFlatGuiQuad(boolean on) {
        st().flatGuiQuad = on;
    }

    /**
     * Emits one quad of legacy geometry (positions in the current matrix space). Corners are x, y, z, u, v, argb, light (and
     * optionally the own-colour flag); normal is the face normal. The corner arrays are only read.
     */
    public static void quad(double[][] v, float nx, float ny, float nz) {
        quad(st(), v[0], v[1], v[2], v[3], nx, ny, nz);
    }

    static void quad(State s, double[] v0, double[] v1, double[] v2, double[] v3, float nx, float ny, float nz) {
        s.quadCount++;
        if (s.texture2d && s.texGenMask != 0 && s.texGenOn[3] && !s.texGenSub) {
            // GL divides the generated coordinates per pixel; here it happens per vertex, so a big quad is cut into a grid first
            s.texGenSub = true;
            try {
                int n = TEXGEN_GRID;
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < n; j++) {
                        quad(s, lerp4(v0, v1, v2, v3, i / (double) n, j / (double) n), lerp4(v0, v1, v2, v3, (i + 1) / (double) n, j / (double) n),
                                lerp4(v0, v1, v2, v3, (i + 1) / (double) n, (j + 1) / (double) n), lerp4(v0, v1, v2, v3, i / (double) n, (j + 1) / (double) n), nx, ny, nz);
                    }
                }
            } finally {
                s.texGenSub = false;
            }
            return;
        }
        if (s.texture2d && s.texGenMask != 0) {
            v0 = texGenerated(s, v0, 0);
            v1 = texGenerated(s, v1, 1);
            v2 = texGenerated(s, v2, 2);
            v3 = texGenerated(s, v3, 3);
        } else if (s.textureMatrix != null && s.texture2d) {
            v0 = textured(s, v0, 0);
            v1 = textured(s, v1, 1);
            v2 = textured(s, v2, 2);
            v3 = textured(s, v3, 3);
        }
        if (s.bounds != null) {
            bound(s.bounds, v0);
            bound(s.bounds, v1);
            bound(s.bounds, v2);
            bound(s.bounds, v3);
        }
        PoseStack p = pose(s);
        if (p == null) return;
        Capture capture = s.capture;
        if (capture != null) {
            org.joml.Matrix4f m = p.last().pose();
            int q = capture.add();
            capture.textures[q] = s.texture;
            // a quad whose UVs came from an atlas icon is drawn against the atlas whatever sheet is bound by name: mapping its UVs as positions in the
            // sheet lands on a wrong tile (leaves drawn by renderStandardBlock next to a fruit overlay drawn by tile index of the block's sheet)
            boolean atlas = defaultSheets && (atlasUv(v0) || atlasUv(v1) || atlasUv(v2) || atlasUv(v3));
            capture.sheets[q] = atlas ? null : s.sheet != null ? s.sheet : s.defaultSheet;
            // In double: captured positions are absolute block coordinates, made block-relative only when baked. Through a
            // float they were snapped to a float's step, 2 blocks at a Sable / Create Aeronautics plot (~20 million blocks
            // out): ChromatiCraft's crystals came out as skewed triangles and Thaumcraft's jar glass vanished on ships.
            int o = q * Capture.STRIDE * Capture.CORNERS;
            o = captureCorner(s, capture.corners, o, m, v0);
            o = captureCorner(s, capture.corners, o, m, v1);
            o = captureCorner(s, capture.corners, o, m, v2);
            captureCorner(s, capture.corners, o, m, v3);
            org.joml.Vector3f tmp = s.normal.set(nx, ny, nz);
            p.last().normal().transform(tmp);
            capture.normals[q * 3] = tmp.x;
            capture.normals[q * 3 + 1] = tmp.y;
            capture.normals[q * 3 + 2] = tmp.z;
            return;
        }
        if (s.sheet != null && net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS.equals(s.texture) && has147Mods()) {
            // 1.4.7 index sheet bound as the block atlas (a renderer that draws part of its model from /terrain.png: RedPower's gates in a slot): the
            // UVs are positions in the 256x256 sheet, which the atlas does not have; they go to the tile the pack cut from it, as IsbrhQuads does for chunks
            double[][] mapped = mapSheetUv(s.sheet, v0, v1, v2, v3);
            if (mapped != null) {
                v0 = mapped[0];
                v1 = mapped[1];
                v2 = mapped[2];
                v3 = mapped[3];
            }
        }
        // one buffer lookup per draw: the emulated state cannot change while a draw's quads are emitted
        VertexConsumer buffer = s.drawBuffer;
        if (buffer == null) {
            buffer = geometryBuffer(s);
            if (s.inDraw) s.drawBuffer = buffer;
        }
        PoseStack.Pose last = p.last();
        boolean entity = s.texture2d && (!depthOnlyMask(s) || texturedDepthMask(s));
        int overlay = s.frames.peek().overlay;
        emitCorner(s, buffer, last, entity, overlay, v0, nx, ny, nz);
        emitCorner(s, buffer, last, entity, overlay, v1, nx, ny, nz);
        emitCorner(s, buffer, last, entity, overlay, v2, nx, ny, nz);
        emitCorner(s, buffer, last, entity, overlay, v3, nx, ny, nz);
    }

    private static volatile Boolean any147;

    /** Whether a 1.4.7 mod is loaded (only their renderers address the vanilla atlas by sheet positions). */
    private static boolean has147Mods() {
        Boolean known = any147;
        if (known == null) {
            known = org.kylepitcock.legacyconnector.core.LegacyMods.ordered().stream().anyMatch(m -> "1.4.7".equals(m.version));
            any147 = known;
        }
        return known;
    }

    /** The corners with their UVs moved from a 1.4.7 sheet's positions into the atlas sprite of the tile the quad lies on; null when the pack has no such tile. */
    private static double[][] mapSheetUv(String sheet, double[] v0, double[] v1, double[] v2, double[] v3) {
        double cu = (v0[3] + v1[3] + v2[3] + v3[3]) / 4, cv = (v0[4] + v1[4] + v2[4] + v3[4]) / 4;
        int col = net.minecraft.util.Mth.clamp((int) Math.floor(cu * 16), 0, 15), row = net.minecraft.util.Mth.clamp((int) Math.floor(cv * 16), 0, 15);
        var tile = IsbrhQuads.sheetTile(sheet, row * 16 + col);
        if (tile == null) return null;
        double[][] out = {v0.clone(), v1.clone(), v2.clone(), v3.clone()};
        for (double[] c : out) {
            double lu = net.minecraft.util.Mth.clamp(c[3] * 16.0 - col, 0.0, 1.0), lv = net.minecraft.util.Mth.clamp(c[4] * 16.0 - row, 0.0, 1.0);
            c[3] = tile.getU0() + lu * (tile.getU1() - tile.getU0());
            c[4] = tile.getV0() + lv * (tile.getV1() - tile.getV0());
        }
        return out;
    }

    private static void bound(double[] bounds, double[] p) {
        for (int i = 0; i < 3; i++) {
            bounds[i] = Math.min(bounds[i], p[i]);
            bounds[3 + i] = Math.max(bounds[3 + i], p[i]);
        }
    }

    private static int captureCorner(State s, double[] out, int o, org.joml.Matrix4f m, double[] c) {
        double x = c[0], y = c[1], z = c[2];
        out[o] = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
        out[o + 1] = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
        out[o + 2] = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
        int n = Math.min(c.length, Capture.STRIDE);
        for (int k = 3; k < n; k++) out[o + k] = c[k];
        for (int k = n; k < Capture.STRIDE; k++) out[o + k] = 0.0D;
        if (n > 5) out[o + 5] = color(s, c);
        return o + Capture.STRIDE;
    }

    /**
     * A corner's colour (ARGB): its own, or while a draw is emitted for a corner without one ({@code [7] == 0}) the colour current at
     * the draw (a display list replays its draws under the caller's glColor). The corner arrays are not changed, so a compiled list can
     * be called by several threads.
     */
    static long color(State s, double[] x) {
        if (s.drawColorSet && x.length > 7 && x[7] == 0.0D) {
            if (s.bakeColor == 1) s.bakeColorDep = true;
            return s.drawColor;
        }
        return (long) x[5];
    }

    private static void emitCorner(State s, VertexConsumer buffer, PoseStack.Pose last, boolean entity, int overlay, double[] x, float nx, float ny, float nz) {
        int argb = (int) color(s, x);
        var vc = buffer.addVertex(last, (float) x[0], (float) x[1], (float) x[2]).setColor(argb);
        if (s.texture2d && (!depthOnlyMask(s) || texturedDepthMask(s))) vc.setUv((float) x[3], (float) x[4]);
        if (entity) {
            vc.setOverlay(overlay);
            vc.setLight(s.lightmap ? (int) x[6] : LightTexture.FULL_BRIGHT); // lightmap unit off: its brightness was not applied
            // GL lighting off in the world: no directional shading (the lit entity shader dimmed Thaumcraft's aspect icons above a node,
            // #152). A normal straight up, not turned by the pose, takes the full diffuse light; the lightmap above still applies.
            // in a flat slot the full light comes from the front: the straight-up normal got none and the icon was drawn at ambient light
            if (!s.lighting && s.flatSlot != null && gui(s) == null) vc.setNormal(s.flatSlot, 0.0F, 0.0F, 1.0F);
            else if (!s.lighting && gui(s) == null) vc.setNormal(0.0F, 1.0F, 0.0F);
            else vc.setNormal(last, nx, ny, nz);
        }
    }

    public static void resetState() {
        State s = st();
        s.lineWidth = 0;
        s.legacyDepthTest = true;
        s.alphaTest = true;
        s.alphaFunc = 516;
        s.alphaRef = 0.1f;
        s.texture2d = true;
        s.blend = false;
        s.cull = false;
        s.blendSrc = 770;
        s.blendDst = 771;
        s.depthTest = true;
        s.depthFunc = 515;
        s.depthWrite = true;
        s.colorWrite = 0xF;
        s.additive = false;
        s.additiveAlpha = false;
        s.lighting = true;
        s.forcedLight = -1;
        s.activeUnit = 0;
        s.lightmap = true;
        s.attribs.clear();
    }

    // glPushAttrib / glPopAttrib over the emulated state. Without them a state change made between the two outlived the
    // pop: ChromatiCraft's tile renderers (drawn for its items in slots too) push all attributes, switch to
    // BlendMode.ADDITIVEDARK with depth writes off and pop, and the block drawn after them took the leftover blending.

    private record Attribs(int mask, boolean texture2d, boolean blend, boolean cull, int blendSrc, int blendDst, boolean legacyDepthTest,
            boolean depthTest, int depthFunc, boolean depthWrite, int colorWrite, boolean lighting, boolean alphaTest, int alphaFunc, float alphaRef, float r, float g, float b, float a,
            int activeUnit, boolean lightmap) {}

    private static final int GL_CURRENT_BIT = 0x1, GL_POLYGON_BIT = 0x8, GL_LIGHTING_BIT = 0x40, GL_DEPTH_BUFFER_BIT = 0x100, GL_ENABLE_BIT = 0x2000,
            GL_COLOR_BUFFER_BIT = 0x4000, GL_TEXTURE_BIT = 0x40000;

    public static void pushAttrib(int mask) {
        State s = st();
        if (s.attribs.size() >= 16) return; // GL's own limit (GL_STACK_OVERFLOW): a renderer that never pops must not grow it
        s.attribs.push(new Attribs(mask, s.texture2d, s.blend, s.cull, s.blendSrc, s.blendDst, s.legacyDepthTest, s.depthTest, s.depthFunc, s.depthWrite,
                s.colorWrite, s.lighting, s.alphaTest, s.alphaFunc, s.alphaRef, s.r, s.g, s.b, s.a, s.activeUnit, s.lightmap));
    }

    /** Puts the saved values back through the legacy GL calls, so the real GL state follows the emulated one. */
    public static void popAttrib() {
        State st = st();
        Attribs s = st.attribs.poll();
        if (s == null) return;
        int m = s.mask();
        int current = st.activeUnit;
        st.activeUnit = 0; // GL_TEXTURE_2D below is the main texture's
        if ((m & (GL_ENABLE_BIT | GL_TEXTURE_BIT)) != 0) {
            enable(3553, s.texture2d()); // GL_TEXTURE_2D
            st.lightmap = s.lightmap(); // DragonAPI's disableEntityLighting between push and pop must not leave everything full bright
        }
        if ((m & (GL_ENABLE_BIT | GL_COLOR_BUFFER_BIT)) != 0) enable(3042, s.blend()); // GL_BLEND
        if ((m & (GL_ENABLE_BIT | GL_POLYGON_BIT)) != 0) enable(2884, s.cull()); // GL_CULL_FACE
        if ((m & (GL_ENABLE_BIT | GL_DEPTH_BUFFER_BIT)) != 0) {
            enable(2929, s.legacyDepthTest()); // GL_DEPTH_TEST
            st.depthTest = s.depthTest(); // a screen's batched geometry depth-tests while its blits do not (see legacyDepthTest)
        }
        if ((m & (GL_ENABLE_BIT | GL_LIGHTING_BIT)) != 0) enable(2896, s.lighting()); // GL_LIGHTING
        if ((m & (GL_ENABLE_BIT | GL_COLOR_BUFFER_BIT)) != 0) enable(3008, s.alphaTest()); // GL_ALPHA_TEST
        if ((m & GL_COLOR_BUFFER_BIT) != 0) legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glAlphaFunc(s.alphaFunc(), s.alphaRef());
        if ((m & GL_COLOR_BUFFER_BIT) != 0) {
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glBlendFunc(s.blendSrc(), s.blendDst());
            int c = s.colorWrite();
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glColorMask((c & 1) != 0, (c & 2) != 0, (c & 4) != 0, (c & 8) != 0);
        }
        if ((m & GL_DEPTH_BUFFER_BIT) != 0) {
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glDepthFunc(s.depthFunc());
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glDepthMask(s.depthWrite());
        }
        if ((m & GL_CURRENT_BIT) != 0) {
            st.bakeColorDep |= st.bakeColor != 0; // the colour goes back to what it was: what the list drew in between depends on it
            color(s.r(), s.g(), s.b(), s.a());
        }
        st.activeUnit = (m & GL_TEXTURE_BIT) != 0 ? s.activeUnit() : current;
    }

    private static void enable(int cap, boolean on) {
        if (on) legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glEnable(cap);
        else legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glDisable(cap);
    }

    /**
     * A GL_LINES segment in the world through the line pipeline (screen-space width); false when there is nowhere to draw it
     * (chunk capture), and the caller draws a thin quad instead.
     */
    public static boolean line(double[] a, double[] b) {
        State s = st();
        PoseStack p = pose(s);
        if (p == null || s.capture != null) return false;
        s.quadCount++;
        if (gui(s) == null) {
            // asked through a method handle: once per draw call (a wireframe display list is thousands of lines), not per line
            boolean shadow;
            if (s.inDraw) {
                if (s.shadowCache == 0) s.shadowCache = IrisState.compatShadowPass() ? (byte) 1 : (byte) 2;
                shadow = s.shadowCache == 1;
            } else shadow = IrisState.compatShadowPass();
            if (shadow) return true; // lines are overlays: none in Iris's shadow map
        }
        VertexConsumer buffer;
        if (s.inDraw && s.lineBuffer != null && s.lineBufferDepth == s.depthTest && s.lineBufferWidth == s.lineWidth) {
            buffer = s.lineBuffer; // the lines of one draw call share their buffer (a lookup per line was the cost of a wireframe)
        } else {
            s.drawBuffer = null; // another render type: the quads' buffer may be ended by this lookup
            buffer = buffers(s).getBuffer(LegacyRenderTypes.lines(s.depthTest, s.lineWidth));
            if (s.inDraw) {
                s.lineBuffer = buffer;
                s.lineBufferDepth = s.depthTest;
                s.lineBufferWidth = s.lineWidth;
            }
        }
        PoseStack.Pose last = p.last();
        float nx = (float) (b[0] - a[0]), ny = (float) (b[1] - a[1]), nz = (float) (b[2] - a[2]);
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        nx /= len;
        ny /= len;
        nz /= len;
        buffer.addVertex(last, (float) a[0], (float) a[1], (float) a[2]).setColor((int) color(s, a)).setNormal(last, nx, ny, nz);
        buffer.addVertex(last, (float) b[0], (float) b[1], (float) b[2]).setColor((int) color(s, b)).setNormal(last, nx, ny, nz);
        return true;
    }

    private static final ResourceLocation WHITE_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    /** Entity-style buffer for the bound texture, used by legacy models. */
    public static VertexConsumer modelBuffer() {
        State s = st();
        // model boxes count as drawn geometry too (an inventory block handler drawing a TESR model: Thaumcraft's crystals)
        s.quadCount++;
        MultiBufferSource buffers = buffers(s);
        // GL_TEXTURE_2D off: the boxes are drawn in the current colour alone. Left on the bound texture they showed whatever was
        // bound last (Advanced Lightsabers' crystals, coloured but with another block's pixels)
        ResourceLocation texture = s.texture2d ? s.texture : WHITE_TEXTURE;
        if (s.armorLayering) return buffers.getBuffer(RenderType.armorCutoutNoCull(texture));
        // blended models keep their blending, as raw geometry does: Thaumcraft's infusion matrix draws its glowing runes as
        // a second additive cube over the stone one, which drew opaque
        if (s.blend && (!s.texture2d || gui(s) == null)) {
            if (s.additive && IrisState.compatPack()) {
                if (IrisState.compatShadowPass()) return DISCARD;
                return buffers.getBuffer(stated(s, LegacyRenderTypes.glow(texture, s.additiveAlpha, !s.additiveAlpha || s.depthTest)));
            }
            if (s.additiveAlpha) return buffers.getBuffer(stated(s, LegacyRenderTypes.additiveAlpha(texture, s.depthTest)));
            if (s.additive) return buffers.getBuffer(stated(s, LegacyRenderTypes.additiveCutout(texture)));
            if (IrisState.compatPack() && binaryAlphaOverlay(s)) {
                // a lamp layer of a few texels drawn as plain alpha shows nothing in vanilla rendering (Doctor Octopus's claw lights:
                // the eye cube sits inside the claw), but a shader pack's entity pass showed it as a solid red cube on every claw
                if (TextureAlpha.sparse(texture)) return DISCARD;
                return buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
            }
            return buffers.getBuffer(stated(s, s.cull ? RenderType.entityTranslucentCull(texture) : RenderType.entityTranslucent(texture)));
        }
        return buffers.getBuffer(s.cull ? RenderType.entityCutout(texture) : RenderType.entityCutoutNoCull(texture));
    }

    /**
     * An alpha-blended model that looks the same drawn as a cutout: plain alpha blending, full colour alpha, depth writes on and
     * a texture of only opaque and clear texels (TextureAlpha). With a shader pack it is drawn as one: Iris draws the translucent
     * entity type in its translucent batch and that did not stay behind the opaque models drawn with it. Fisk's Heroes redraws
     * Doctor Octopus's claws with a lamp texture (clear but for the red eye cube, which sits inside the claw with only its face
     * showing), and the whole eye cube drew over the claw as a solid red cube.
     */
    private static boolean binaryAlphaOverlay(State s) {
        if (s.bakeColor == 1) s.bakeColorDep = true;
        return s.blendSrc == 770 && s.blendDst == 771 && s.a >= 0.999F && s.depthWrite && s.depthTest && TextureAlpha.binary(s.texture);
    }

    /**
     * Drawing legacy armor: models go in front of the body they lie on, as modern armor does (Fisk's Heroes' suits use the
     * body's own boxes and lost to the skin at the same depth).
     */
    public static void setArmorLayering(boolean on) {
        st().armorLayering = on;
    }

    // ------------------------------------------------------------------ baked display lists (see BakedLists)

    /** Everything a display list's output depends on that it does not set itself: the emulated state at the call and the frame's light. */
    record BakeState(ResourceLocation texture, String sheet, boolean texture2d, boolean blend, boolean cull, boolean depthTest, boolean additive,
            boolean additiveAlpha, boolean lighting, boolean lightmap, boolean legacyDepthTest, boolean depthWrite, boolean lineMode,
            boolean armorLayering, boolean exactDepthState, boolean compatPack, int forcedLight, int blendSrc, int blendDst, int blendSrcA, int blendDstA, int depthFunc,
            int colorWrite, int light, int overlay, int kind, float r, float g, float b, float a) {}

    /** Calls that could not be baked by reason (1 no frame, 2 screen, 3 no buffers, 4 capture, 5 projection, 6 texture matrix, 7 texgen, 8 bounds, 9 matrix mode, 10 texture unit, 11 glBegin open, 12 item, 13 nested frames, 14 shadow pass); racy counts for logs. */
    static final int[] NOT_ELIGIBLE = new int[15];

    /** A baking run: the frame the list's draws go to, instead of the caller's. */
    static final class BakeRun {
        final State s;
        final PoseStack pose;
        private final Frame frame;
        private final int glChanges, attribs;

        private BakeRun(State s, PoseStack pose, Frame frame) {
            this.s = s;
            this.pose = pose;
            this.frame = frame;
            this.glChanges = s.gl.changes;
            this.attribs = s.attribs.size();
        }

        /** Whether the list left the caller's GL as it found it: no real GL change, attribute stack balanced. */
        boolean clean() {
            return s.gl.changes == glChanges && s.attribs.size() == attribs;
        }
    }

    /**
     * The state a display list call would draw under, or null when the call is not one that may be baked: not on the render thread, in a
     * screen, in a capture, under a legacy projection or texture matrix, in Iris's shadow pass, or with legacy code in the middle of a
     * draw. The geometry of a baked list is drawn at the call, not batched with the caller's, so only world frames qualify.
     */
    static BakeState bakeState() {
        if (!RenderSystem.isOnRenderThread()) return null;
        State s = st();
        Frame f = s.frames.peek();
        int no = f == null ? 1 : f.gui != null ? 2 : f.buffers == null ? 3 : s.capture != null ? 4 : s.projection != null ? 5
                : s.textureMatrix != null ? 6 : s.texGenMask != 0 ? 7 : s.bounds != null ? 8 : s.matrixMode != GL_MODELVIEW ? 9
                : s.activeUnit != 0 ? 10 : s.immediate.isDrawing() ? 11 : !s.itemBrightness.isEmpty() ? 12 : s.frames.size() > 4 ? 13
                : IrisState.compatShadowPass() ? 14 : 0;
        if (no != 0) {
            NOT_ELIGIBLE[no]++;
            return null;
        }
        return new BakeState(s.texture, s.sheet, s.texture2d, s.blend, s.cull, s.depthTest, s.additive, s.additiveAlpha, s.lighting, s.lightmap,
                s.legacyDepthTest, s.depthWrite, s.lineMode, s.armorLayering, f.exactDepthState, IrisState.compatPack(), s.forcedLight,
                s.blendSrc, s.blendDst, s.blendSrcA, s.blendDstA, s.depthFunc, s.colorWrite, f.light, f.overlay, f.kind, s.r, s.g, s.b, s.a);
    }

    /** The caller's current pose (positions of a baked list are placed with it). */
    static PoseStack.Pose callerPose() {
        PoseStack p = pose(st());
        return p == null ? null : p.last();
    }

    static BakeRun beginBake(MultiBufferSource recorder) {
        State s = st();
        Frame top = s.frames.peek();
        PoseStack pose = new PoseStack();
        Frame f = new Frame(null, pose, recorder, top.light, top.overlay, pose.last(), false, top.kind, top.exactDepthState);
        BakeRun r = new BakeRun(s, pose, f);
        s.frames.push(f);
        s.bakeColor = 1;
        s.bakeColorDep = false;
        return r;
    }

    /** Whether what the list drew depends on the colour it was called with. */
    static boolean bakeColorDependent(BakeRun run) {
        return run.s.bakeColorDep;
    }

    /** The colour after the list when it set one itself (r, g, b, a), else null. */
    static float[] bakeColorSet(BakeRun run) {
        State s = run.s;
        return s.bakeColor == 2 ? new float[] {s.r, s.g, s.b, s.a} : null;
    }

    /** Puts the colour a baked list leaves behind (what its replay would have set last). */
    static void setColorAfterBake(float[] c) {
        State s = st();
        s.r = c[0];
        s.g = c[1];
        s.b = c[2];
        s.a = c[3];
    }

    /** The same state with the colour left out of the comparison. */
    static BakeState withoutColor(BakeState k) {
        return new BakeState(k.texture(), k.sheet(), k.texture2d(), k.blend(), k.cull(), k.depthTest(), k.additive(), k.additiveAlpha(), k.lighting(), k.lightmap(),
                k.legacyDepthTest(), k.depthWrite(), k.lineMode(), k.armorLayering(), k.exactDepthState(), k.compatPack(), k.forcedLight(), k.blendSrc(),
                k.blendDst(), k.blendSrcA(), k.blendDstA(), k.depthFunc(), k.colorWrite(), k.light(), k.overlay(), k.kind(), 0, 0, 0, 0);
    }

    /** Ends a baking run and puts the emulated state back as it was at the call (the list ran against it only to be recorded). */
    static void endBake(BakeRun run, BakeState before) {
        State s = run.s;
        Frame f = s.frames.peek();
        if (f == run.frame) s.frames.pop();
        s.bakeColor = 0;
        s.texture = before.texture();
        s.sheet = before.sheet();
        s.texture2d = before.texture2d();
        s.blend = before.blend();
        s.cull = before.cull();
        s.depthTest = before.depthTest();
        s.additive = before.additive();
        s.additiveAlpha = before.additiveAlpha();
        s.lighting = before.lighting();
        s.lightmap = before.lightmap();
        s.legacyDepthTest = before.legacyDepthTest();
        s.depthWrite = before.depthWrite();
        s.lineMode = before.lineMode();
        s.armorLayering = before.armorLayering();
        s.forcedLight = before.forcedLight();
        s.blendSrc = before.blendSrc();
        s.blendDst = before.blendDst();
        s.blendSrcA = before.blendSrcA();
        s.blendDstA = before.blendDstA();
        s.depthFunc = before.depthFunc();
        s.colorWrite = before.colorWrite();
        s.r = before.r();
        s.g = before.g();
        s.b = before.b();
        s.a = before.a();
    }

    /** Whether the emulated state is what {@code before} says (a list that changes the state for its caller cannot be baked). */
    static boolean bakeStateIs(BakeState before, boolean ignoreColor) {
        State s = st();
        Frame f = s.frames.peek();
        if (f == null || s.matrixMode != GL_MODELVIEW || s.activeUnit != 0 || !s.itemBrightness.isEmpty()) return false;
        BakeState now = bakeStateNow(s, f);
        return ignoreColor ? withoutColor(now).equals(withoutColor(before)) : now.equals(before);
    }

    /** Which parts of the emulated state differ from {@code before} (log text for a list that cannot be baked). */
    static String bakeStateDiff(BakeState before) {
        State s = st();
        Frame f = s.frames.peek();
        if (f == null) return "no frame";
        BakeState now = bakeStateNow(s, f);
        StringBuilder out = new StringBuilder();
        try {
            for (var c : BakeState.class.getRecordComponents()) {
                Object a = c.getAccessor().invoke(before), b = c.getAccessor().invoke(now);
                if (!java.util.Objects.equals(a, b)) out.append(c.getName()).append(' ').append(a).append("->").append(b).append("; ");
            }
        } catch (ReflectiveOperationException e) {
            out.append(e);
        }
        if (s.matrixMode != GL_MODELVIEW) out.append("matrixMode; ");
        if (s.activeUnit != 0) out.append("activeUnit; ");
        return out.toString();
    }

    static long quads() {
        return st().quadCount;
    }

    private static BakeState bakeStateNow(State s, Frame f) {
        return new BakeState(s.texture, s.sheet, s.texture2d, s.blend, s.cull, s.depthTest, s.additive, s.additiveAlpha, s.lighting, s.lightmap,
                s.legacyDepthTest, s.depthWrite, s.lineMode, s.armorLayering, f.exactDepthState, IrisState.compatPack(), s.forcedLight,
                s.blendSrc, s.blendDst, s.blendSrcA, s.blendDstA, s.depthFunc, s.colorWrite, f.light, f.overlay, f.kind, s.r, s.g, s.b, s.a);
    }

    // ------------------------------------------------------------------ matrix stack

    public static void push() {
        State s = st();
        if (s.matrixMode == GL_TEXTURE) {
            s.textureStack.push(s.textureMatrix == null ? new org.joml.Matrix4f() : new org.joml.Matrix4f(s.textureMatrix));
            return;
        }
        if (s.matrixMode == GL_PROJECTION) {
            if (beginProjection(s)) s.projectionStack.push(new org.joml.Matrix4f(s.projection));
            return;
        }
        s.modelIdentityPending = false;
        PoseStack p = pose(s);
        if (p != null) {
            p.pushPose();
            Frame top = s.frames.peek();
            if (top != null && top.pose == p) top.open[0]++;
        } else s.strayPushes++;
    }

    public static void pop() {
        State s = st();
        if (s.matrixMode == GL_TEXTURE) {
            GuiMatrices scope = s.guiMatrices.peek();
            int floor = scope == null ? 0 : scope.textureStack.size();
            if (s.textureStack.size() > floor) s.textureMatrix = s.textureStack.pop();
            return;
        }
        if (s.matrixMode == GL_PROJECTION) {
            GuiMatrices scope = s.guiMatrices.peek();
            int floor = scope == null ? 0 : scope.projectionStack.size();
            if (s.projection == null || s.projectionStack.size() <= floor) return;
            org.joml.Matrix4f previous = s.projectionStack.pop();
            if (s.projectionStack.isEmpty() && previous.equals(s.savedProjection) && (scope == null || scope.projection == null)) endProjection(s);
            else setProjection(s, previous);
            return;
        }
        s.modelIdentityPending = false;
        Frame f = s.frames.peek();
        PoseStack p = f == null ? null : f.pose;
        // A pop with nothing pushed (legacy code is sloppy) must not remove the caller's base matrix: the caller's own pushes are
        // below it, and once the base is gone end() pops the whole stack looking for it (an item drawn in FTB Quests then failed
        // with an empty PoseStack in ItemRenderer.render).
        if (p != null) {
            if (!p.clear() && p.last() != f.base && f.open[0] > 0) {
                p.popPose();
                f.open[0]--;
            }
        } else if (s.strayPushes > 0) {
            s.strayPushes--;
        }
    }

    public static void translate(double x, double y, double z) {
        State s = st();
        if (s.matrixMode != GL_MODELVIEW && multMatrix(s, new org.joml.Matrix4f().translation((float) x, (float) y, (float) z))) return;
        PoseStack p = pose(s);
        if (p != null) p.translate(x, y, z);
    }

    public static void rotate(float degrees, float x, float y, float z) {
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len == 0) return;
        State s = st();
        if (s.matrixMode != GL_MODELVIEW && multMatrix(s, new org.joml.Matrix4f().rotation((float) Math.toRadians(degrees), x / len, y / len, z / len))) return;
        PoseStack p = pose(s);
        if (p == null) return;
        p.mulPose(s.rotation.rotationAxis((float) Math.toRadians(degrees), x / len, y / len, z / len));
    }

    public static void scale(float x, float y, float z) {
        State s = st();
        if (s.matrixMode != GL_MODELVIEW && multMatrix(s, new org.joml.Matrix4f().scaling(x, y, z))) return;
        PoseStack p = pose(s);
        if (p != null) p.scale(x, y, z);
    }

    // ------------------------------------------------------------------ matrix modes (glMatrixMode)
    //
    // 1.7.10 code switches to GL_TEXTURE to scroll or scale texture coordinates (glints, energy fields) and to GL_PROJECTION
    // to draw its own perspective or orthographic view (Galacticraft's galaxy map, 3D previews in screens). Without the modes
    // those calls landed on the model-view matrix and moved the geometry instead.

    public static void matrixMode(int mode) {
        st().matrixMode = mode;
    }

    /** glLoadIdentity: the texture or legacy projection matrix, or the model-view while a legacy projection is in use. */
    public static void loadIdentity() {
        loadMatrix(new org.joml.Matrix4f());
    }

    public static void loadMatrix(org.joml.Matrix4f m) {
        State s = st();
        if (s.matrixMode == GL_TEXTURE) {
            s.textureMatrix = new org.joml.Matrix4f(m);
        } else if (s.matrixMode == GL_PROJECTION) {
            if (beginProjection(s)) setProjection(s, m);
        } else if (s.projection == null && pose(s) != null && m.equals(new org.joml.Matrix4f())) {
            // glPushMatrix, glLoadIdentity, then glMatrixMode(GL_PROJECTION): the identity belongs to the projection the code is about to
            // start; beginProjection puts it into the pose (the HUD pass sits at a raised depth that a projection of its own would clip)
            s.modelIdentityPending = true;
        } else if (s.projection != null && pose(s) != null) {
            // the model-view: only once the legacy code has its own projection (1.7.10's identity then means "no camera");
            // under the modern projection an identity would drop the screen or world transform the legacy code never set up
            pose(s).last().pose().set(m);
            pose(s).last().normal().identity();
        }
    }

    /** glMultMatrix, glOrtho and glFrustum (and translate/rotate/scale) in the texture or projection mode; false in the model-view mode. */
    public static boolean multMatrix(org.joml.Matrix4f m) {
        return multMatrix(st(), m);
    }

    private static boolean multMatrix(State s, org.joml.Matrix4f m) {
        if (s.matrixMode == GL_TEXTURE) {
            if (s.textureMatrix == null) s.textureMatrix = new org.joml.Matrix4f();
            s.textureMatrix.mul(m);
            return true;
        }
        if (s.matrixMode == GL_PROJECTION) {
            if (beginProjection(s)) setProjection(s, new org.joml.Matrix4f(s.projection).mul(m));
            return true;
        }
        return false;
    }

    /**
     * Starts emulating the projection: the modern one is saved, and the modern base model-view (the screen's depth offset)
     * moves into the current pose so that it can be identity while legacy code projects with its own matrix. False without a
     * legacy frame or off the render thread (then the calls are ignored as before).
     */
    private static boolean beginProjection(State s) {
        if (s.projection != null) return true;
        PoseStack p = pose(s);
        if (p == null || !RenderSystem.isOnRenderThread()) return false;
        flushBatch(s);
        s.savedProjection = new org.joml.Matrix4f(RenderSystem.getProjectionMatrix());
        s.savedSorting = RenderSystem.getVertexSorting();
        s.savedModelView = new org.joml.Matrix4f(RenderSystem.getModelViewMatrix());
        s.projection = new org.joml.Matrix4f(s.savedProjection);
        s.foldedPose = p.last();
        s.foldedPose.pose().mulLocal(s.savedModelView);
        if (s.modelIdentityPending) {
            s.foldedPose.pose().identity();
            s.foldedPose.normal().identity();
        }
        s.modelIdentityPending = false;
        var stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        RenderSystem.applyModelViewMatrix();
        return true;
    }

    private static void setProjection(State s, org.joml.Matrix4f m) {
        try {
            flushBatch(s);
        } finally {
            s.projection = new org.joml.Matrix4f(m);
            RenderSystem.setProjectionMatrix(s.projection, s.savedSorting);
        }
    }

    /** Puts the modern projection and model-view back (the legacy code popped its projection, or the frame ended). */
    private static void endProjection(State s) {
        if (s.projection == null) return;
        try {
            flushBatch(s);
        } finally {
            try {
                RenderSystem.setProjectionMatrix(s.savedProjection, s.savedSorting);
            } finally {
                try {
                    RenderSystem.getModelViewStack().popMatrix();
                    RenderSystem.applyModelViewMatrix();
                } finally {
                    // The folded base may sit below the top pose when legacy code pops projection first.
                    if (s.foldedPose != null) s.foldedPose.pose().mulLocal(new org.joml.Matrix4f(s.savedModelView).invert());
                    s.projection = null;
                    s.projectionStack.clear();
                    s.foldedPose = null;
                }
            }
        }
    }

    /** Draws the geometry batched so far, before the projection it was meant for changes. */
    private static void flushBatch(State s) {
        GuiGraphics gui = gui(s);
        if (gui != null) {
            mcc$flushGui(gui);
        } else {
            MultiBufferSource.BufferSource source = batched(buffers(s));
            if (source != null) source.endBatch();
        }
    }

    private static final java.lang.reflect.Field OUTLINE_SOURCE = outlineSourceField();

    private static java.lang.reflect.Field outlineSourceField() {
        try {
            return net.neoforged.fml.util.ObfuscationReflectionHelper.findField(net.minecraft.client.renderer.OutlineBufferSource.class, "bufferSource");
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * The shared buffer behind a frame's buffers, or null when there is none to draw early. A glowing entity is drawn through an
     * {@code OutlineBufferSource}, which wraps that buffer: left unflushed, its layers were drawn later with whatever GL state came
     * after, so a glowing legacy mob drew its layers in the wrong order and behind translucent blocks.
     */
    private static MultiBufferSource.BufferSource batched(MultiBufferSource buffers) {
        if (buffers instanceof MultiBufferSource.BufferSource source) return source;
        if (buffers instanceof net.minecraft.client.renderer.OutlineBufferSource && OUTLINE_SOURCE != null) {
            try {
                return (MultiBufferSource.BufferSource) OUTLINE_SOURCE.get(buffers);
            } catch (IllegalAccessException e) {
                return null;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ glTexGen

    public static void mcc$texGenEnable(int coord, boolean on) {
        if (coord < 0 || coord > 3) return;
        State s = st();
        s.texGenOn[coord] = on;
        int mask = 0;
        for (int i = 0; i < 4; i++) if (s.texGenOn[i]) mask |= 1 << i;
        s.texGenMask = mask;
    }

    /** {@code glTexGeni(GL_S..GL_Q, GL_TEXTURE_GEN_MODE, mode)}. */
    public static void mcc$texGeni(int coord, int pname, int param) {
        coord -= 0x2000;
        if (coord < 0 || coord > 3 || pname != 0x2500) return;
        st().texGenMode[coord] = param;
    }

    /** {@code glTexGen(GL_S..GL_Q, GL_OBJECT_PLANE | GL_EYE_PLANE, plane)}; an eye plane is taken through the inverse of the current modelview matrix, as GL does. */
    public static void mcc$texGenPlane(int coord, int pname, float x, float y, float z, float w) {
        coord -= 0x2000;
        if (coord < 0 || coord > 3) return;
        State s = st();
        if (pname == 0x2501) {
            s.texGenObjPlane[coord] = new float[] {x, y, z, w};
        } else if (pname == 0x2502) {
            org.joml.Vector4f v = new org.joml.Vector4f(x, y, z, w);
            PoseStack p = pose(s);
            if (p != null) new org.joml.Matrix4f(p.last().pose()).invert().transpose().transform(v);
            s.texGenEyePlane[coord] = new float[] {v.x, v.y, v.z, v.w};
        }
    }

    /**
     * Texture coordinates of a corner generated from its position (object or eye linear planes, the others keep the corner's own), then through the
     * emulated texture matrix with the perspective divide: the end-portal style effect of Thaumcraft's eldritch obelisk panel and other legacy
     * renderers.
     */
    private static final int TEXGEN_GRID = 8;

    /** Bilinear point of a corner quad: position and texture coordinates interpolated (indices 0 to 4), colour and light taken from the first corner. */
    private static double[] lerp4(double[] v0, double[] v1, double[] v2, double[] v3, double u, double w) {
        double[] r = v0.clone();
        for (int k = 0; k < Math.min(5, v0.length); k++) {
            r[k] = (1 - u) * (1 - w) * v0[k] + u * (1 - w) * v1[k] + u * w * v2[k] + (1 - u) * w * v3[k];
        }
        return r;
    }

    private static double[] texGenerated(State s, double[] v, int slot) {
        double[] out = s.uvScratch[slot];
        if (out.length < v.length) out = s.uvScratch[slot] = new double[v.length];
        System.arraycopy(v, 0, out, 0, v.length);
        for (int k = v.length; k < out.length; k++) out[k] = 0.0D;
        float x = (float) v[0], y = (float) v[1], z = (float) v[2];
        float[] c = {(float) v[3], (float) v[4], 0F, 1F};
        org.joml.Vector4f eye = null;
        for (int i = 0; i < 4; i++) {
            if (!s.texGenOn[i]) continue;
            int mode = s.texGenMode[i];
            if (mode == 0x2401) {
                float[] pl = s.texGenObjPlane[i];
                c[i] = pl[0] * x + pl[1] * y + pl[2] * z + pl[3];
            } else if (mode == 0x2400) {
                if (eye == null) {
                    eye = new org.joml.Vector4f(x, y, z, 1F);
                    PoseStack p = pose(s);
                    if (p != null) p.last().pose().transform(eye);
                }
                float[] pl = s.texGenEyePlane[i];
                c[i] = pl[0] * eye.x + pl[1] * eye.y + pl[2] * eye.z + pl[3] * eye.w;
            }
        }
        org.joml.Vector4f tc = new org.joml.Vector4f(c[0], c[1], c[2], c[3]);
        if (s.textureMatrix != null) s.textureMatrix.transform(tc);
        float w = tc.w;
        if (Math.abs(w) > 1.0E-6F && w != 1F) {
            tc.x /= w;
            tc.y /= w;
        }
        out[3] = tc.x;
        out[4] = tc.y;
        return out;
    }

    /** Texture coordinates of a corner through the emulated texture matrix, into the scratch corner {@code slot}. */
    private static double[] textured(State s, double[] v, int slot) {
        double[] out = s.uvScratch[slot];
        if (out.length < v.length) out = s.uvScratch[slot] = new double[v.length];
        System.arraycopy(v, 0, out, 0, v.length);
        for (int k = v.length; k < out.length; k++) out[k] = 0.0D;
        s.textureMatrix.transform(s.uv.set((float) v[3], (float) v[4], 0F, 1F));
        out[3] = s.uv.x;
        out[4] = s.uv.y;
        return out;
    }

    private static void resetMatrixModes(State s) {
        endProjection(s);
        s.matrixMode = GL_MODELVIEW;
        s.textureMatrix = null;
        s.textureStack.clear();
        java.util.Arrays.fill(s.texGenOn, false);
        s.texGenMask = 0;
    }
}
