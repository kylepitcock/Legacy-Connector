package legacyconnector.v1_7_10.net.minecraft.util;

/** Mouse movement since the last frame (1.7.10 grabbed the mouse through this). */
public class MouseHelper {
    public int deltaX;
    public int deltaY;
    private double mcc$lastX = Double.NaN;
    private double mcc$lastY = Double.NaN;
    private static volatile long mcc$lastConsumedFrame = -1L;

    /** Captures the mouse again for playing (no screen open). */
    public void grabMouseCursor() {
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) Client.grabMouseCursor();
        mcc$resetCursor();
    }

    /**
     * Frees the cursor (centred) while playing: mods do this for in-game menus picked with the mouse (Thaumcraft's focus
     * radial, held on the focus key).
     */
    public void ungrabMouseCursor() {
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) Client.ungrabMouseCursor();
        mcc$resetCursor();
    }

    public void mouseXYChange() {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return;
        try {
            if (Client.updateFromMouse(this)) {
                mcc$markConsumed(org.kylepitcock.legacyconnector.v1_7_10.client.ClientEvents1710.currentFrame());
            }
        } catch (RuntimeException | LinkageError e) {
            deltaX = 0;
            deltaY = 0;
        }
    }

    /** Client-only Minecraft/MouseHandler access in its own class so a dedicated server never loads {@code Minecraft} while verifying {@link MouseHelper}. */
    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    private static final class Client {
        static void grabMouseCursor() {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.screen == null && mc.isWindowActive()) mc.mouseHandler.grabMouse();
        }

        static void ungrabMouseCursor() {
            net.minecraft.client.Minecraft.getInstance().mouseHandler.releaseMouse();
        }

        static boolean updateFromMouse(MouseHelper helper) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc == null || mc.mouseHandler == null) return false;
            helper.mcc$updateDelta(mc.mouseHandler.xpos(), mc.mouseHandler.ypos());
            return true;
        }
    }

    void mcc$resetCursor() {
        deltaX = 0;
        deltaY = 0;
        mcc$lastX = Double.NaN;
        mcc$lastY = Double.NaN;
        mcc$lastConsumedFrame = -1L;
    }

    static void mcc$markConsumed(long frame) {
        mcc$lastConsumedFrame = frame;
    }

    static boolean mcc$isConsumed(long currentFrame) {
        return mcc$lastConsumedFrame >= 0 && currentFrame == mcc$lastConsumedFrame;
    }

    /** True while a legacy mod is actively polling {@link #mouseXYChange()} in the current frame. */
    public static boolean mcc$isConsumed() {
        try {
            return mcc$isConsumed(org.kylepitcock.legacyconnector.v1_7_10.client.ClientEvents1710.currentFrame());
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** Updates {@link #deltaX}/{@link #deltaY} in LWJGL 2 convention (up is positive Y), preserving sub-pixel remainders. */
    void mcc$updateDelta(double x, double y) {
        if (Double.isNaN(mcc$lastX) || Double.isNaN(mcc$lastY)) {
            mcc$lastX = x;
            mcc$lastY = y;
            deltaX = 0;
            deltaY = 0;
            return;
        }
        int dx = (int) (x - mcc$lastX);
        int dy = (int) (mcc$lastY - y);
        mcc$lastX += dx;
        mcc$lastY -= dy;
        deltaX = dx;
        deltaY = dy;
    }
}
