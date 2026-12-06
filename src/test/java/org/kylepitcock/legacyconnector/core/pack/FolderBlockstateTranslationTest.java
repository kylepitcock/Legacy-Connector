package org.kylepitcock.legacyconnector.core.pack;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FolderBlockstateTranslationTest {
    private static ResourceLocation id(String namespace, String path) { return ResourceLocation.fromNamespaceAndPath(namespace, path); }
    private static void write(Path path, String content) throws Exception { Files.createDirectories(path.getParent()); Files.writeString(path, content); }

    @Test void ambiguousFolderOverridesAreNotSelected(@TempDir Path game) throws Exception {
        var location = id("example", "blockstates/stone.json");
        Path resources = game.resolve("resources/example/blockstates/stone.json");
        Path load = game.resolve("config/txloader/load/example/blockstates/stone.json");
        Path force = game.resolve("config/txloader/forceload/ExAmPle/BlockStates/StOnE.JSON");
        write(resources, "resources"); write(load, "load"); write(force, "force");
        assertNull(GameResourcesFolderPack.legacyBlockstates(game).get(location));
        Files.delete(force);
        assertNull(GameResourcesFolderPack.legacyBlockstates(game).get(location));
        Files.delete(load);
        assertEquals(resources, GameResourcesFolderPack.legacyBlockstates(game).get(location));
        var mixed = game.resolve("config/txloader/forceload/ExAmPle/BlockStates/MiXeD.JSON");
        write(mixed, "mixed");
        assertEquals(mixed, GameResourcesFolderPack.legacyBlockstates(game).get(id("example", "blockstates/mixed.json")));
        assertNull(GameResourcesFolderPack.legacyBlockstates(game).get(id("example", "models/block/stone.json")));
        assertEquals("resources", Files.readString(resources));
    }

    @Test void readsActualDj2FolderStateWhenAvailable() throws Exception {
        String game = System.getenv("DJ2_RESOURCE_TEST_GAME_DIR");
        org.junit.jupiter.api.Assumptions.assumeTrue(game != null && !game.isBlank());
        var location = id("contenttweaker", "blockstates/baykoks_bloodied_stone.json");
        Path source = GameResourcesFolderPack.legacyBlockstates(Path.of(game)).get(location);
        assertNotNull(source);
        try (var in = Files.newInputStream(source)) {
            assertNotNull(in);
            var json = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(1, json.get("forge_marker").getAsInt());
            assertTrue(json.getAsJsonObject("defaults").has("model"));
            assertFalse(json.getAsJsonObject("variants").getAsJsonArray("normal").get(0).getAsJsonObject().has("model"));
        }
    }

    @Test void convertedStateStaysAtFolderLayerAcrossPackOrders(@TempDir Path root) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        var location = id("example", "blockstates/stone.json");
        Path source = root.resolve("folder/example/blockstates/stone.json");
        write(source, "legacy");
        write(root.resolve("folder/example/blockstates/other.json"), "other");
        write(root.resolve("folder/example/models/block/stone.json"), "model");
        write(root.resolve("user/example/blockstates/stone.json"), "user");
        var info = new PackLocationInfo("test", Component.literal("test"), PackSource.BUILT_IN, Optional.empty());
        var field = GameResourcesFolderPack.class.getDeclaredField("TRANSLATED_BLOCKSTATES");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var publication = (ThreadLocal<java.util.Map<ResourceLocation, GameResourcesFolderPack.ConvertedBlockstate>>) field.get(null);
        var previous = publication.get();
        try {
            publication.set(java.util.Map.of());
            // Construct folder before publishing, then read after all packs have opened.
            var folder = new GameResourcesFolderPack(info, root.resolve("folder"));
            var user = new GameResourcesFolderPack(info, root.resolve("user"));
            var converted = new GameResourcesFolderPack.ConvertedBlockstate(source, () -> "translated".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            publication.set(java.util.Map.of(location, converted));
            assertEquals("translated", read(folder.getResource(PackType.CLIENT_RESOURCES, location)));
            assertEquals("other", read(folder.getResource(PackType.CLIENT_RESOURCES, id("example", "blockstates/other.json"))));
            assertEquals("model", read(folder.getResource(PackType.CLIENT_RESOURCES, id("example", "models/block/stone.json"))));
            var listed = new java.util.HashMap<ResourceLocation, String>();
            folder.listResources(PackType.CLIENT_RESOURCES, "example", "blockstates", (loc, supplier) -> {
                try { listed.put(loc, read(supplier)); } catch (Exception e) { throw new RuntimeException(e); }
            });
            assertEquals("translated", listed.get(location));
            assertEquals("other", listed.get(id("example", "blockstates/other.json")));
            try (var manager = new net.minecraft.server.packs.resources.MultiPackResourceManager(PackType.CLIENT_RESOURCES, java.util.List.of(user, folder))) {
                assertEquals("translated", new String(manager.getResource(location).orElseThrow().open().readAllBytes()));
            }
            try (var manager = new net.minecraft.server.packs.resources.MultiPackResourceManager(PackType.CLIENT_RESOURCES, java.util.List.of(folder, user))) {
                assertEquals("user", new String(manager.getResource(location).orElseThrow().open().readAllBytes()));
                var stack = manager.getResourceStack(location);
                assertEquals(2, stack.size());
                try (var in = stack.get(0).open()) { assertEquals("translated", new String(in.readAllBytes())); }
                try (var in = stack.get(1).open()) { assertEquals("user", new String(in.readAllBytes())); }
            }
            // The generated pack no longer contains this state. It may be above the source and user pack
            // without reintroducing a copy that overrides an intervening user resource.
            var ctor = GeneratedPack.class.getDeclaredConstructor(PackLocationInfo.class, PackType.class, boolean.class, boolean.class);
            ctor.setAccessible(true);
            var generatedPack = ctor.newInstance(info, PackType.CLIENT_RESOURCES, false, true);
            try (var manager = new net.minecraft.server.packs.resources.MultiPackResourceManager(PackType.CLIENT_RESOURCES, java.util.List.of(folder, user, generatedPack))) {
                assertEquals("user", new String(manager.getResource(location).orElseThrow().open().readAllBytes()));
                assertEquals(2, manager.getResourceStack(location).size());
            }
            // A lower user blockstate remains in the stack and can contribute disjoint variants.
            try (var manager = new net.minecraft.server.packs.resources.MultiPackResourceManager(PackType.CLIENT_RESOURCES, java.util.List.of(user, folder, generatedPack))) {
                var stack = manager.getResourceStack(location);
                assertEquals(2, stack.size());
                try (var in = stack.get(0).open()) { assertEquals("user", new String(in.readAllBytes())); }
                try (var in = stack.get(1).open()) { assertEquals("translated", new String(in.readAllBytes())); }
            }
            publication.set(java.util.Map.of());
            assertEquals("translated", read(folder.getResource(PackType.CLIENT_RESOURCES, location)));
            var reloaded = new GameResourcesFolderPack(info, root.resolve("folder"));
            assertEquals("legacy", read(reloaded.getResource(PackType.CLIENT_RESOURCES, location)));
        } finally { publication.set(previous); }
    }

    @Test void packOpeningFreezesPublicationBeforeWorkerReads(@TempDir Path root) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        var location = id("example", "blockstates/stone.json");
        Path source = root.resolve("example/blockstates/stone.json");
        write(source, "legacy");
        var info = new PackLocationInfo("test", Component.literal("test"), PackSource.BUILT_IN, Optional.empty());
        var folder = new GameResourcesFolderPack(info, root);
        GameResourcesFolderPack.setTranslatedBlockstates(java.util.Map.of(location,
                new GameResourcesFolderPack.ConvertedBlockstate(source, () -> "converted".getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        try (var manager = new net.minecraft.server.packs.resources.MultiPackResourceManager(PackType.CLIENT_RESOURCES, java.util.List.of(folder))) {
            GameResourcesFolderPack.setTranslatedBlockstates(java.util.Map.of());
            var worker = java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                assertEquals("converted", worker.submit(() -> {
                    try (var in = manager.getResource(location).orElseThrow().open()) { return new String(in.readAllBytes()); }
                }).get());
            } finally { worker.shutdownNow(); }
        } finally { GameResourcesFolderPack.setTranslatedBlockstates(java.util.Map.of()); }
    }

    private static String read(net.minecraft.server.packs.resources.IoSupplier<java.io.InputStream> source) throws Exception {
        try (var in = source.get()) { return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8); }
    }
}
