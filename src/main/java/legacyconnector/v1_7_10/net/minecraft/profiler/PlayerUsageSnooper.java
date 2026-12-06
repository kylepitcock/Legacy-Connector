package legacyconnector.v1_7_10.net.minecraft.profiler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 1.7.10's usage snooper as a source of environment facts ({@code Minecraft.getPlayerUsageSnooper().getCurrentStats()}): the modern game sends
 * no snooper data, so nothing is sent; the stats are those 1.7.10 gathered about the machine and the game, computed when asked.
 */
public class PlayerUsageSnooper {
    /** The client's snooper (not a 1.7.10 member). */
    public static final PlayerUsageSnooper mcc$CLIENT = new PlayerUsageSnooper();
    private final long minecraftStartTimeMilis = System.currentTimeMillis();

    public Map<String, String> getCurrentStats() {
        Map<String, String> out = new LinkedHashMap<>();
        Runtime runtime = Runtime.getRuntime();
        out.put("memory_total", Long.toString(runtime.totalMemory()));
        out.put("memory_max", Long.toString(runtime.maxMemory()));
        out.put("memory_free", Long.toString(runtime.freeMemory()));
        out.put("cpu_cores", Integer.toString(runtime.availableProcessors()));
        out.put("os_name", System.getProperty("os.name"));
        out.put("os_version", System.getProperty("os.version"));
        out.put("os_architecture", System.getProperty("os.arch"));
        out.put("java_version", System.getProperty("java.version"));
        out.put("version", "1.7.10");
        out.put("run_time", Long.toString((System.currentTimeMillis() - minecraftStartTimeMilis) / 60000L * 1000L));
        try {
            ClientStats.addTo(out);
        } catch (RuntimeException | LinkageError e) {
            // a dedicated server, or a client not set up yet: the machine's stats only
        }
        return out;
    }

    public long getMinecraftStartTimeMillis() {
        return minecraftStartTimeMilis;
    }

    public boolean isSnooperRunning() {
        return false;
    }

    public void startSnooper() {
    }

    public void stopSnooper() {
    }

    public void addMemoryStatsToSnooper() {
    }

    /** Client-only facts, in a nested class so a dedicated server never loads the client classes while verifying the snooper. */
    private static final class ClientStats {
        static void addTo(Map<String, String> out) {
                var mc = net.minecraft.client.Minecraft.getInstance();
                if (mc != null) {
                    out.put("fps", Integer.toString(mc.getFps()));
                    out.put("vsync_enabled", Boolean.toString(mc.options.enableVsync().get()));
                    out.put("client_brand", net.minecraft.client.ClientBrandRetriever.getClientModName());
                    out.put("launched_version", mc.getLaunchedVersion());
                    // the GL strings can only be read on the render thread
                    if (com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) {
                        out.put("opengl_version", com.mojang.blaze3d.platform.GlUtil.getOpenGLVersion());
                        out.put("opengl_vendor", com.mojang.blaze3d.platform.GlUtil.getVendor());
                    }
                }
        }
    }
}
