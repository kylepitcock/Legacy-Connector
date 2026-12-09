package org.kylepitcock.legacyconnector.v1_7_10.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** A legacy GUI that throws (a tile entity that has not arrived yet, a missing API) is closed instead of crashing the game. */
public final class ScreenGuard {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Gui");

    /** Classes of the legacy screens that failed this session. */
    private static final java.util.Set<String> BROKEN = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private ScreenGuard() {}

    /** A modern screen showing a legacy one. */
    public interface Host {
        Object mcc$hosted();
    }

    /**
     * Whether a screen of this class failed before. Such a screen no longer takes the place of the title screen or another screen of
     * the game: closing a broken main menu replacement opens the title screen, which the mod replaced again, until the stack ran out.
     */
    public static boolean broken(Object legacyScreen) {
        return legacyScreen != null && BROKEN.contains(legacyScreen.getClass().getName());
    }

    /** Like {@link #run} without closing the screen: for code that runs while the screen is being closed already. */
    public static boolean runQuiet(Object screen, Runnable code) {
        try {
            code.run();
            return true;
        } catch (RuntimeException | LinkageError e) {
            LOG.error("The legacy GUI {} failed while closing", screen.getClass().getName(), e);
            return false;
        }
    }

    /** Runs legacy GUI code; on failure logs it, closes the screen and tells the player. Returns false then. */
    public static boolean run(Object screen, Runnable code) {
        try {
            code.run();
            return true;
        } catch (RuntimeException | LinkageError e) {
            LOG.error("The legacy GUI {} failed and was closed", screen.getClass().getName(), e);
            if (screen instanceof Host host && host.mcc$hosted() != null) BROKEN.add(host.mcc$hosted().getClass().getName());
            var mc = Minecraft.getInstance();
            mc.execute(() -> {
                if (mc.screen == screen) mc.setScreen(null);
                if (mc.player != null) mc.player.displayClientMessage(Component.literal("A legacy GUI failed and was closed: " + e), false);
            });
            return false;
        }
    }
}
