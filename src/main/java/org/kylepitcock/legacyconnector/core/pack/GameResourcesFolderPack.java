package org.kylepitcock.legacyconnector.core.pack;

import com.google.gson.JsonObject;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Folders 1.7.10 served as assets: {@code <game dir>/resources/<domain>/<path>} (Custom Main Menu keeps its images in
 * {@code resources/mainmenu}) and TXLoader's {@code config/txloader/load|forceload/<domain>/<path>} (GT New Horizons puts
 * its main menu texts there). Each is a pack that only exists when its folder does. Names match regardless of case, as the
 * legacy resource system did, and {@code lang/<locale>.lang} files are served as the {@code .json} files 1.13+ reads.
 */
public final class GameResourcesFolderPack extends AbstractPackResources {
    /** A translated blockstate and the exact folder file it replaces. */
    public record ConvertedBlockstate(Path source, java.util.function.Supplier<byte[]> contents) {}
    private static final ThreadLocal<Map<ResourceLocation, ConvertedBlockstate>> TRANSLATED_BLOCKSTATES = ThreadLocal.withInitial(Map::of);

    /** Each pack set is opened and then handed to the resource manager on the same thread. */
    public static void setTranslatedBlockstates(Map<ResourceLocation, ConvertedBlockstate> sources) {
        TRANSLATED_BLOCKSTATES.set(Map.copyOf(sources));
    }

    private final Path root;
    // Pack data is first queried after the pack set has been opened; freeze that reload's publication on first read.
    private volatile Map<ResourceLocation, ConvertedBlockstate> converted;

    private Map<ResourceLocation, ConvertedBlockstate> conversionSnapshot() {
        Map<ResourceLocation, ConvertedBlockstate> snapshot = converted;
        if (snapshot == null) {
            synchronized (this) {
                if (converted == null) converted = TRANSLATED_BLOCKSTATES.get();
                snapshot = converted;
            }
        }
        return snapshot;
    }

    private IoSupplier<InputStream> resource(ResourceLocation id, Path file) {
        if (id.getPath().startsWith("models/") && id.getPath().endsWith(".json"))
            return () -> new ByteArrayInputStream(modelWithLegacyReferences(file));
        if (!id.getPath().startsWith("blockstates/") || !id.getPath().endsWith(".json")) return open(file);
        ConvertedBlockstate translated = conversionSnapshot().get(id);
        if (translated != null && file.equals(translated.source()))
            return () -> new ByteArrayInputStream(translated.contents().get());
        return open(file);
    }

    /** Per namespace: lower-cased path (as the modern resource system names it) -> file. */
    private final Map<String, Map<String, Path>> files = new HashMap<>();

    /** The source bytes before a legacy blockstate is converted for the host. */
    public IoSupplier<InputStream> rawResource(ResourceLocation id) {
        Map<String, Path> entries = files.get(id.getNamespace());
        Path file = entries == null ? null : entries.get(id.getPath());
        return file == null ? null : open(file);
    }

    GameResourcesFolderPack(PackLocationInfo location, Path root) {
        super(location);
        this.root = root;
        index();
    }

    public static void onAddPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        Path game = FMLPaths.GAMEDIR.get();
        add(event, "legacyconnector_resources_folder", "resources folder", game.resolve("resources"));
        add(event, "legacyconnector_txloader_load", "TXLoader load folder", game.resolve("config/txloader/load"));
        add(event, "legacyconnector_txloader_forceload", "TXLoader forceload folder", game.resolve("config/txloader/forceload"));
    }

    private static void add(AddPackFindersEvent event, String id, String title, Path dir) {
        if (!Files.isDirectory(dir)) return;
        PackLocationInfo info = new PackLocationInfo(id, Component.literal("Legacy Connector: " + title), PackSource.BUILT_IN, Optional.empty());
        Pack.ResourcesSupplier supplier = new Pack.ResourcesSupplier() {
            @Override
            public PackResources openPrimary(PackLocationInfo location) {
                return new GameResourcesFolderPack(location, dir);
            }

            @Override
            public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                return new GameResourcesFolderPack(location, dir);
            }
        };
        Pack pack = Pack.readMetaAndCreate(info, supplier, PackType.CLIENT_RESOURCES, new PackSelectionConfig(true, Pack.Position.TOP, false));
        if (pack != null) event.addRepositorySource(consumer -> consumer.accept(pack));
    }

    private void index() {
        try (Stream<Path> dirs = Files.list(root)) {
            dirs.filter(Files::isDirectory).forEach(d -> {
                String ns = d.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!ResourceLocation.isValidNamespace(ns)) return;
                Map<String, Path> out = files.computeIfAbsent(ns, k -> new HashMap<>());
                try (Stream<Path> walk = Files.walk(d)) {
                    walk.filter(Files::isRegularFile).forEach(f -> {
                        String rel = d.relativize(f).toString().replace('\\', '/').toLowerCase(Locale.ROOT);
                        if (rel.startsWith("lang/") && rel.endsWith(".lang")) rel = rel.substring(0, rel.length() - ".lang".length()) + ".json";
                        Path previous = out.get(rel);
                        if (previous == null || preferFile(root, rel, f, previous)) out.put(rel, f);
                    });
                } catch (IOException ignored) {
                    // an unreadable folder offers nothing
                }
            });
        } catch (IOException ignored) {
            // nothing to serve
        }
    }

    /** A real JSON beats a converted lang file; otherwise use the exact lowercase file if one exists. */
    private static boolean preferFile(Path root, String normalized, Path candidate, Path previous) {
        String a = root.relativize(candidate).toString().replace('\\', '/');
        String b = root.relativize(previous).toString().replace('\\', '/');
        if (normalized.startsWith("lang/") && normalized.endsWith(".json")) {
            boolean aJson = a.toLowerCase(Locale.ROOT).endsWith(".json");
            boolean bJson = b.toLowerCase(Locale.ROOT).endsWith(".json");
            if (aJson != bJson) return aJson;
        }
        int aSlash = a.indexOf('/');
        int bSlash = b.indexOf('/');
        String aNamespace = a.substring(0, aSlash);
        String bNamespace = b.substring(0, bSlash);
        boolean aNamespaceLower = aNamespace.equals(aNamespace.toLowerCase(Locale.ROOT));
        boolean bNamespaceLower = bNamespace.equals(bNamespace.toLowerCase(Locale.ROOT));
        if (aNamespaceLower != bNamespaceLower) return aNamespaceLower;
        String aPath = a.substring(aSlash + 1);
        String bPath = b.substring(bSlash + 1);
        boolean aLower = aPath.equals(aPath.toLowerCase(Locale.ROOT));
        boolean bLower = bPath.equals(bPath.toLowerCase(Locale.ROOT));
        if (aLower != bLower) return aLower;
        return a.compareTo(b) < 0; // stable when the folder contains multiple case variants
    }

    /** 1.12 ResourceLocation lowercased model and texture paths; modern model parsing rejects uppercase. */
    private static byte[] modelWithLegacyReferences(Path file) throws IOException {
        byte[] source = Files.readAllBytes(file);
        try {
            var json = com.google.gson.JsonParser.parseString(new String(source, StandardCharsets.UTF_8));
            if (!json.isJsonObject()) return source;
            JsonObject model = json.getAsJsonObject();
            boolean changed = normalizeModelReference(model, "parent");
            var textures = model.get("textures");
            if (textures != null && textures.isJsonObject()) {
                for (String key : textures.getAsJsonObject().keySet()) changed |= normalizeModelReference(textures.getAsJsonObject(), key);
            }
            var overrides = model.get("overrides");
            if (overrides != null && overrides.isJsonArray()) {
                for (var override : overrides.getAsJsonArray())
                    if (override.isJsonObject()) changed |= normalizeModelReference(override.getAsJsonObject(), "model");
            }
            return changed ? json.toString().getBytes(StandardCharsets.UTF_8) : source;
        } catch (RuntimeException e) {
            return source;
        }
    }

    private static boolean normalizeModelReference(JsonObject object, String key) {
        var value = object.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return false;
        String text = value.getAsString();
        String lower = text.toLowerCase(Locale.ROOT);
        if (text.startsWith("#") || text.equals(lower) || ResourceLocation.tryParse(lower) == null) return false;
        object.addProperty(key, lower);
        return true;
    }

    /** The resource manager requests filters on the opening thread before asynchronous resource reads begin. */
    @Override
    public <T> T getMetadataSection(net.minecraft.server.packs.metadata.MetadataSectionSerializer<T> serializer) throws IOException {
        if (serializer.getMetadataSectionName().equals(net.minecraft.server.packs.resources.ResourceFilterSection.TYPE.getMetadataSectionName())) {
            conversionSnapshot();
            return null;
        }
        return super.getMetadataSection(serializer);
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... elements) {
        if (elements.length == 1 && elements[0].equals(PACK_META)) {
            int format = SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES);
            byte[] meta = ("{\"pack\":{\"pack_format\":" + format + ",\"description\":\"1.7.10 resources folder\"}}").getBytes(StandardCharsets.UTF_8);
            return () -> new ByteArrayInputStream(meta);
        }
        return null;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
        if (type != PackType.CLIENT_RESOURCES) return null;
        Map<String, Path> ns = files.get(location.getNamespace());
        Path file = ns == null ? null : ns.get(location.getPath());
        return file == null ? null : resource(location, file);
    }

    /** Snapshot uniquely sourced folder blockstates using the packs' case-insensitive indexing.
     * If multiple folders offer the same id, their order may have been changed by the user, so leave that id untouched.
     */
    public static Map<ResourceLocation, Path> legacyBlockstates(Path game) {
        Map<ResourceLocation, Path> result = new LinkedHashMap<>();
        Set<ResourceLocation> ambiguous = new HashSet<>();
        var info = new PackLocationInfo("legacy-folder-scan", Component.literal("legacy folder scan"), PackSource.BUILT_IN, Optional.empty());
        // Preserve the exact indexed path as well as the normalized id.
        for (Path root : new Path[] {game.resolve("resources"), game.resolve("config/txloader/load"), game.resolve("config/txloader/forceload")}) {
            var pack = new GameResourcesFolderPack(info, root);
            pack.files.forEach((namespace, entries) -> entries.forEach((path, file) -> {
                if (!path.startsWith("blockstates/") || !path.endsWith(".json")) return;
                var id = ResourceLocation.tryBuild(namespace, path);
                if (id == null || ambiguous.contains(id)) return;
                if (result.containsKey(id)) {
                    result.remove(id);
                    ambiguous.add(id);
                } else result.put(id, file);
            }));
        }
        return Map.copyOf(result);
    }

    private static IoSupplier<InputStream> open(Path file) {
        if (file.toString().endsWith(".lang")) return () -> new ByteArrayInputStream(langToJson(file));
        if (file.toString().toLowerCase(Locale.ROOT).endsWith(".png.mcmeta")) {
            return () -> new ByteArrayInputStream(animationMetadata(file));
        }
        return () -> Files.newInputStream(file);
    }

    /** 1.12 parsed texture metadata leniently and ignored null or array animation frames. */
    private static byte[] animationMetadata(Path file) throws IOException {
        byte[] source = Files.readAllBytes(file);
        try {
            String text = new String(source, StandardCharsets.UTF_8);
            if (text.startsWith("\uFEFF")) text = text.substring(1);
            var root = com.google.gson.JsonParser.parseString(text);
            if (!root.isJsonObject()) return source;
            var animation = root.getAsJsonObject().get("animation");
            if (animation != null && animation.isJsonObject()) {
                var frames = animation.getAsJsonObject().get("frames");
                if (frames != null && frames.isJsonArray()) {
                    var array = frames.getAsJsonArray();
                    for (int i = array.size() - 1; i >= 0; i--) {
                        if (array.get(i).isJsonNull() || array.get(i).isJsonArray()) array.remove(i);
                    }
                }
            }
            return root.toString().getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            // Leave genuinely malformed metadata to the game's normal error reporting.
            return source;
        }
    }

    /** A 1.7.10 {@code key=value} lang file as a 1.13+ JSON lang file. */
    private static byte[] langToJson(Path file) throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (!line.isEmpty() && line.charAt(0) == '﻿') line = line.substring(1);
            if (line.isBlank() || line.startsWith("#")) continue;
            int eq = line.indexOf('=');
            if (eq > 0) entries.put(line.substring(0, eq), line.substring(eq + 1));
        }
        JsonObject json = new JsonObject();
        entries.forEach(json::addProperty);
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type != PackType.CLIENT_RESOURCES) return;
        Map<String, Path> ns = files.get(namespace);
        if (ns == null) return;
        String prefix = path.endsWith("/") ? path : path + "/";
        ns.forEach((rel, file) -> {
            if (!rel.startsWith(prefix)) return;
            ResourceLocation rl = ResourceLocation.tryBuild(namespace, rel);
            if (rl != null) output.accept(rl, resource(rl, file));
        });
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? new HashSet<>(files.keySet()) : new HashSet<>();
    }

    @Override
    public void close() {
    }
}
