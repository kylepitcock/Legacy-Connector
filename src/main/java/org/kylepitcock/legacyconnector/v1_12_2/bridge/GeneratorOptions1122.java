package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.LoggerFactory;

/**
 * A world's 1.12 generator options string ({@code WorldInfo.getGeneratorOptions}): modern worlds have no such field, so a world a mod
 * creates with one keeps it in a file of its save (Topography stores the chosen preset there).
 */
public final class GeneratorOptions1122 {
    private GeneratorOptions1122() {}

    private static final String FILE = "legacyconnector-generator-options.txt";
    private static final Map<MinecraftServer, String> READ = new WeakHashMap<>();
    private static volatile String next;

    static {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, GeneratorOptions1122::onAboutToStart);
    }

    /** The options of the world about to be created. */
    public static void forNextWorld(String options) {
        next = options;
    }

    private static void onAboutToStart(ServerAboutToStartEvent event) {
        String options = next;
        next = null;
        if (options == null || options.isEmpty()) return;
        try {
            Files.writeString(file(event.getServer()), options, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LoggerFactory.getLogger("LegacyConnector/WorldTypes").warn("Could not store the world's generator options", e);
        }
    }

    public static synchronized String of(MinecraftServer server) {
        return READ.computeIfAbsent(server, s -> {
            try {
                Path file = file(s);
                return Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
            } catch (IOException e) {
                return "";
            }
        });
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(FILE);
    }
}
