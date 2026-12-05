package org.kylepitcock.legacyconnector.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Legacy games ran a screen's init again when the window was resized, so mods placed their buttons anew. Some modern screens (world
 * creation, options) only move their own widgets then and fire no init event; for those the legacy init events are replayed before the
 * first frame at the new size. Render thread only.
 */
public final class ResizedScreens {
    private static final Map<Screen, Watch> WATCHED = new WeakHashMap<>();
    private static boolean listening;

    private ResizedScreens() {}

    private static final class Watch {
        int width;
        int height;
        java.util.function.Consumer<Screen> relayout;
    }

    /** Called from a screen's init: {@code relayout} runs if the size changes without another init. It must not hold the screen. */
    public static void watch(Screen screen, java.util.function.Consumer<Screen> relayout) {
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(ResizedScreens::onRender);
        }
        Watch watch = new Watch();
        watch.width = screen.width;
        watch.height = screen.height;
        watch.relayout = relayout;
        WATCHED.put(screen, watch);
    }

    private static void onRender(ScreenEvent.Render.Pre e) {
        Screen screen = e.getScreen();
        Watch watch = WATCHED.get(screen);
        if (watch == null || watch.width == screen.width && watch.height == screen.height) return;
        watch.width = screen.width;
        watch.height = screen.height;
        watch.relayout.accept(screen);
    }
}
