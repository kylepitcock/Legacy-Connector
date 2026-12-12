package legacyconnector.v1_12_2.net.minecraft.client.shader;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;

/**
 * 1.12.2 framebuffer, backed by a modern {@link RenderTarget}: a mod's own framebuffer is a {@link TextureTarget} of its size, and
 * {@link #mcc$main()} ({@code Minecraft.getFramebuffer()}) is the game's main target. The public ids (framebuffer object, colour
 * texture, depth buffer) are the modern target's GL names, so mods that bind them with raw GL calls get the real objects. Unbinding
 * returns drawing to the main target, as binding framebuffer 0 returned it to the window in 1.12.
 */
public class Framebuffer {
    private static Framebuffer main;
    public int framebufferTextureWidth;
    public int framebufferTextureHeight;
    public int framebufferWidth;
    public int framebufferHeight;
    public boolean useDepth;
    public int framebufferObject = -1;
    public int framebufferTexture = -1;
    public int depthBuffer = -1;
    public float[] framebufferColor = new float[] {1.0F, 1.0F, 1.0F, 0.0F};
    public int framebufferFilter = 9728;
    private volatile RenderTarget mcc$target;
    private final boolean mcc$isMain;
    private final boolean mcc$isGameMain;
    private final DeferredStencilRequest mcc$stencilRequests = new DeferredStencilRequest();
    private static final java.util.concurrent.atomic.AtomicBoolean mcc$stencilFailureLogged = new java.util.concurrent.atomic.AtomicBoolean();

    public Framebuffer(int width, int height, boolean useDepthIn) {
        this.useDepth = useDepthIn;
        this.mcc$isMain = false;
        this.mcc$isGameMain = false;
        createBindFramebuffer(width, height);
    }

    private Framebuffer(RenderTarget target, boolean gameMain) {
        this.useDepth = target.useDepth;
        this.mcc$isMain = true;
        this.mcc$isGameMain = gameMain;
        this.mcc$target = target;
        mcc$sync();
    }

    /** The game's main framebuffer ({@code Minecraft.getFramebuffer()}). */
    public static synchronized Framebuffer mcc$main() {
        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        if (main == null || main.mcc$target != target) main = new Framebuffer(target, true);
        main.mcc$sync();
        return main;
    }

    /** A view of a target the shim does not own (a post chain's temporary target): never resized or deleted through it. */
    public static Framebuffer mcc$wrap(RenderTarget target) {
        return target == null ? null : new Framebuffer(target, false);
    }

    /** The modern target (null before it was created). */
    public RenderTarget mcc$target() {
        return mcc$target;
    }

    private void mcc$sync() {
        if (mcc$target == null) return;
        framebufferWidth = mcc$target.viewWidth;
        framebufferHeight = mcc$target.viewHeight;
        framebufferTextureWidth = mcc$target.width;
        framebufferTextureHeight = mcc$target.height;
        framebufferObject = mcc$target.frameBufferId;
        framebufferTexture = mcc$target.getColorTextureId();
        depthBuffer = useDepth ? mcc$target.getDepthTextureId() : -1;
        framebufferFilter = mcc$target.filterMode;
    }

    private static boolean renderThread() {
        return com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread();
    }

    public void createBindFramebuffer(int width, int height) {
        framebufferWidth = framebufferTextureWidth = width;
        framebufferHeight = framebufferTextureHeight = height;
        if (mcc$isMain || !renderThread() || width <= 0 || height <= 0) return;
        if (mcc$target == null) mcc$target = new TextureTarget(width, height, useDepth, Minecraft.ON_OSX);
        else mcc$target.resize(width, height, Minecraft.ON_OSX);
        mcc$target.setClearColor(framebufferColor[0], framebufferColor[1], framebufferColor[2], framebufferColor[3]);
        mcc$sync();
    }

    public void createFramebuffer(int width, int height) {
        createBindFramebuffer(width, height);
    }

    public void deleteFramebuffer() {
        if (mcc$isMain || mcc$target == null || !renderThread()) return;
        mcc$target.destroyBuffers();
        mcc$target = null;
        framebufferObject = framebufferTexture = depthBuffer = -1;
    }

    public boolean enableStencil() {
        RenderTarget target = mcc$target;
        if (target == null) return false;
        if (!target.isStencilEnabled()) {
            if (renderThread()) {
                target.enableStencil();
                mcc$sync();
            } else {
                // Registration runs on a worker while the render thread waits inside client loading.
                // Waiting here would deadlock: the render queue is drained only after loading ends.
                // The caller reads the answer once (iChunUtil caches "stencils available" at init): report the pending enable as done.
                mcc$stencilPending = true;
                mcc$stencilRequests.submit(target, () -> mcc$isGameMain
                                ? Minecraft.getInstance().getMainRenderTarget() : mcc$target,
                        call -> com.mojang.blaze3d.systems.RenderSystem.recordRenderCall(call::run),
                        () -> {
                        if (!target.isStencilEnabled()) {
                            target.enableStencil();
                            mcc$sync();
                        }
                    }, t -> {
                        mcc$stencilPending = false;
                        if (mcc$stencilFailureLogged.compareAndSet(false, true))
                            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Framebuffer")
                                    .warn("Could not enable the requested legacy stencil buffer", t);
                });
            }
        }
        return target.isStencilEnabled() || mcc$stencilPending;
    }

    private volatile boolean mcc$stencilPending;

    public boolean isStencilEnabled() {
        return mcc$target != null && (mcc$target.isStencilEnabled() || mcc$stencilPending);
    }

    public void checkFramebufferComplete() {
        if (mcc$target != null) mcc$target.checkStatus();
    }

    public void setFramebufferFilter(int framebufferFilterIn) {
        framebufferFilter = framebufferFilterIn;
        if (mcc$target != null && renderThread()) mcc$target.setFilterMode(framebufferFilterIn);
    }

    public void bindFramebufferTexture() {
        if (mcc$target != null) mcc$target.bindRead();
    }

    public void unbindFramebufferTexture() {
        if (mcc$target != null) mcc$target.unbindRead();
    }

    public void bindFramebuffer(boolean setViewport) {
        if (mcc$target != null && renderThread()) {
            org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.flushPending();
            mcc$target.bindWrite(setViewport);
        }
    }

    public void unbindFramebuffer() {
        if (!renderThread()) return;
        org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.flushPending();
        if (mcc$target != null) mcc$target.unbindWrite();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    public void setFramebufferColor(float red, float green, float blue, float alpha) {
        framebufferColor[0] = red;
        framebufferColor[1] = green;
        framebufferColor[2] = blue;
        framebufferColor[3] = alpha;
        if (mcc$target != null) mcc$target.setClearColor(red, green, blue, alpha);
    }

    public void framebufferClear() {
        if (mcc$target == null || !renderThread()) return;
        org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.flushPending();
        mcc$target.setClearColor(framebufferColor[0], framebufferColor[1], framebufferColor[2], framebufferColor[3]);
        mcc$target.clear(Minecraft.ON_OSX);
        if (!mcc$isMain) Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    public void framebufferRender(int width, int height) {
        framebufferRenderExt(width, height, true);
    }

    /** Draws the colour texture over the whole window (a mod's loading screen, a blurred copy). */
    public void framebufferRenderExt(int width, int height, boolean disableBlend) {
        if (mcc$target == null || !renderThread()) return;
        mcc$target.blitToScreen(width, height, disableBlend);
    }
}
