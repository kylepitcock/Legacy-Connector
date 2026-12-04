package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A world's 1.12 generator settings ({@code WorldInfo.getGeneratorOptions}, the {@code generatorName}, {@code generatorOptions},
 * {@code RandomSeed} and {@code MapFeatures} keys of level.dat). Modern worlds have no options string, so it is kept in a file of the
 * save, and the 1.12 keys are added to level.dat whenever it is written: mods read level.dat themselves while the server is about to
 * start (Topography takes the chosen preset from there).
 */
public final class GeneratorOptions1122 {
    private GeneratorOptions1122() {}

    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/WorldTypes");
    private static final String FILE = "legacyconnector-generator-options.txt";

    /** The 1.12 settings of one save folder; a null type name is not known yet. */
    private record Settings(String typeName, String options) {}

    private static final Map<Path, Settings> SAVES = new ConcurrentHashMap<>();
    private static volatile String nextFolder;
    private static volatile Settings next;
    private static boolean registered;

    /** Hooks the server start; called once by the 1.12.2 platform. */
    public static synchronized void register() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, GeneratorOptions1122::onAboutToStart);
    }

    /** The world type and options of the world about to be created in the save folder. */
    public static void forNextWorld(String folder, String typeName, String options) {
        register();
        next = new Settings(typeName, options == null ? "" : options);
        nextFolder = folder;
    }

    private static void onAboutToStart(ServerAboutToStartEvent event) {
        MinecraftServer server = event.getServer();
        Path root = root(server);
        Settings settings = settingsOf(server, root);
        SAVES.put(root, settings);
        try {
            if (!settings.options().isEmpty()) Files.writeString(root.resolve(FILE), settings.options(), StandardCharsets.UTF_8);
            // the level.dat on disk was written before the settings were known (dedicated server, a world made by an earlier build)
            Path dat = root.resolve("level.dat");
            if (Files.isRegularFile(dat)) {
                CompoundTag tag = NbtIo.readCompressed(dat, NbtAccounter.unlimitedHeap());
                if (patch(tag, root)) NbtIo.writeCompressed(tag, dat);
            }
        } catch (IOException e) {
            LOG.warn("Could not store the world's 1.12 generator settings", e);
        }
    }

    private static Settings settingsOf(MinecraftServer server, Path root) {
        Settings pending = SAVES.get(root);
        String options = pending != null ? pending.options() : "";
        if (options.isEmpty()) options = readFile(root);
        // a 1.12 dedicated server made its worlds with generator-settings of server.properties
        if (options.isEmpty() && server.isDedicatedServer()) options = serverProperty(server, "generator-settings");
        return new Settings(typeName(server), "{}".equals(options) ? "" : options);
    }

    private static String typeName(MinecraftServer server) {
        try {
            var stem = server.registryAccess().registryOrThrow(Registries.LEVEL_STEM).get(LevelStem.OVERWORLD);
            if (stem == null) return null;
            if (stem.generator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource) return "flat";
            var own = legacyconnector.v1_12_2.net.minecraft.world.WorldType.mcc$ofSettings(stem.generator());
            return own != null ? own.getName() : "default";
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Could not tell the world's 1.12 world type: {}", e.toString());
            return null;
        }
    }

    private static String readFile(Path root) {
        try {
            Path file = root.resolve(FILE);
            return Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
        } catch (IOException e) {
            return "";
        }
    }

    private static String serverProperty(MinecraftServer server, String key) {
        Path file = server.getServerDirectory().resolve("server.properties");
        if (!Files.isRegularFile(file)) return "";
        try (InputStream in = Files.newInputStream(file)) {
            Properties properties = new Properties();
            properties.load(in);
            return properties.getProperty(key, "").trim();
        } catch (IOException e) {
            return "";
        }
    }

    /** A level.dat about to be written into a save folder (root tag with {@code Data}). */
    public static void onSaveLevelData(Path levelDirectory, CompoundTag tag) {
        String folder = nextFolder;
        Settings pending = next;
        Path root = normalize(levelDirectory);
        if (pending != null && folder != null && root.getFileName() != null && folder.equals(root.getFileName().toString())) {
            next = null;
            nextFolder = null;
            SAVES.put(root, pending);
            if (!pending.options().isEmpty()) {
                try {
                    Files.createDirectories(root);
                    Files.writeString(root.resolve(FILE), pending.options(), StandardCharsets.UTF_8);
                } catch (IOException e) {
                    LOG.warn("Could not store the world's generator options", e);
                }
            }
        }
        patch(tag, root);
    }

    /** Adds the 1.12 keys to the level.dat tag; true when it changed. */
    private static boolean patch(CompoundTag tag, Path root) {
        Settings settings = SAVES.get(root);
        if (settings == null || !tag.contains("Data", 10)) return false;
        CompoundTag data = tag.getCompound("Data");
        CompoundTag before = data.copy();
        if (settings.typeName() != null) {
            data.putString("generatorName", settings.typeName());
            data.putInt("generatorVersion", "default".equals(settings.typeName()) ? 1 : 0);
        }
        data.putString("generatorOptions", settings.options());
        if (data.contains("WorldGenSettings", 10)) {
            CompoundTag gen = data.getCompound("WorldGenSettings");
            data.putLong("RandomSeed", gen.getLong("seed"));
            data.putBoolean("MapFeatures", gen.getBoolean("generate_features"));
        }
        return !before.equals(data);
    }

    public static String of(MinecraftServer server) {
        Path root = root(server);
        Settings settings = SAVES.get(root);
        if (settings != null) return settings.options();
        return readFile(root);
    }

    private static Path root(MinecraftServer server) {
        return normalize(server.getWorldPath(LevelResource.ROOT));
    }

    private static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }
}
