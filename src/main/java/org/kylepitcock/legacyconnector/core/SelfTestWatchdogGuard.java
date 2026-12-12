package org.kylepitcock.legacyconnector.core;

import java.lang.reflect.Field;
import net.minecraft.server.MinecraftServer;
import net.minecraft.Util;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.kylepitcock.legacyconnector.core.flags.Flags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Test rig only (runs with the in-game self tests): the self tests all run inside the one {@code ServerStartedEvent}, i.e. one server
 * tick, and load chunks with blocking {@code getChunk} calls (the village test generates a hundred or more). Under load (other servers
 * on the machine, TerraBlender surface rules) that tick passes the vanilla watchdog's 60 s and the server is killed as "hung" although
 * it only waits for world generation. While the self tests run, a daemon thread keeps the tick clock current so the watchdog never
 * sees the long tick; it stops as soon as the real tick loop advances.
 */
public final class SelfTestWatchdogGuard {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/SelfTest");

    private SelfTestWatchdogGuard() {}

    public static void register() {
        if (!Flags.ENTITY_SELF_TEST.on()) return;
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ServerStartedEvent e) -> start(e.getServer()));
    }

    private static void start(MinecraftServer server) {
        final Field field;
        try {
            field = MinecraftServer.class.getDeclaredField("nextTickTimeNanos");
            field.setAccessible(true);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            LOG.warn("Self-test watchdog guard unavailable ({}); a slow self test can trip the 60 s server watchdog (use max-tick-time=-1)", ex.toString());
            return;
        }
        final int startTick = server.getTickCount();
        Thread t = new Thread(() -> {
            while (server.getTickCount() == startTick && server.isRunning()) {
                try {
                    field.setLong(server, Util.getNanos());
                    Thread.sleep(500);
                } catch (InterruptedException | ReflectiveOperationException | RuntimeException ex) {
                    return;
                }
            }
        }, "legacyconnector-selftest-tickclock");
        t.setDaemon(true);
        t.start();
    }
}
