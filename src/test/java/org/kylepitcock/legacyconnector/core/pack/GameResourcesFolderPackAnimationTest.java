package org.kylepitcock.legacyconnector.core.pack;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GameResourcesFolderPackAnimationTest {
    @org.junit.jupiter.api.BeforeAll static void bootstrapVersion() { net.minecraft.SharedConstants.tryDetectVersion(); }
    private static final String LEGACY = """
            {
              "animation": {
                "interpolate": true,
                "frametime": 60,
                "frames": [
                  {index: 0, time: 10},
                  [0, 1],
                  {index: 1, time: 12},
                  {index: 2, time: 13},
                  {index: 1, time: 12},
                ]
              },
              "custom": {"values": [null, 1]}
            }
            """;

    @Test void servesStrictAnimationWithoutChangingOriginal(@TempDir Path root) throws Exception {
        Path dir = root.resolve("example/textures/items");
        Files.createDirectories(dir);
        Path meta = dir.resolve("key.png.mcmeta");
        Path png = dir.resolve("key.png");
        Files.writeString(meta, LEGACY);
        byte[] image = {1, 2, 3};
        Files.write(png, image);
        var info = new PackLocationInfo("test", Component.literal("test"), PackSource.BUILT_IN, Optional.empty());
        var pack = new GameResourcesFolderPack(info, root);
        var id = ResourceLocation.fromNamespaceAndPath("example", "textures/items/key.png.mcmeta");
        byte[] served;
        try (var in = pack.getResource(PackType.CLIENT_RESOURCES, id).get()) { served = in.readAllBytes(); }
        assertArrayEquals(LEGACY.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(meta));
        var strict = new JsonReader(new InputStreamReader(new ByteArrayInputStream(served), StandardCharsets.UTF_8));
        strict.setLenient(false);
        readValue(strict);
        assertEquals(com.google.gson.stream.JsonToken.END_DOCUMENT, strict.peek());
        var rootJson = JsonParser.parseString(new String(served, StandardCharsets.UTF_8)).getAsJsonObject();
        var anim = rootJson.getAsJsonObject("animation");
        assertEquals(60, anim.get("frametime").getAsInt());
        assertTrue(anim.get("interpolate").getAsBoolean());
        var frames = anim.getAsJsonArray("frames");
        assertEquals(List.of(0, 1, 2, 1), java.util.stream.StreamSupport.stream(frames.spliterator(), false)
                .map(e -> e.getAsJsonObject().get("index").getAsInt()).toList());
        assertEquals(List.of(10, 12, 13, 12), java.util.stream.StreamSupport.stream(frames.spliterator(), false)
                .map(e -> e.getAsJsonObject().get("time").getAsInt()).toList());
        assertTrue(rootJson.getAsJsonObject("custom").getAsJsonArray("values").get(0).isJsonNull());
        try (var in = pack.getResource(PackType.CLIENT_RESOURCES,
                ResourceLocation.fromNamespaceAndPath("example", "textures/items/key.png")).get()) {
            assertArrayEquals(image, in.readAllBytes());
        }
        List<byte[]> listed = new ArrayList<>();
        pack.listResources(PackType.CLIENT_RESOURCES, "example", "textures/items", (location, supplier) -> {
            if (location.equals(id)) try (var in = supplier.get()) { listed.add(in.readAllBytes()); }
            catch (java.io.IOException e) { throw new RuntimeException(e); }
        });
        assertEquals(1, listed.size());
        assertArrayEquals(served, listed.get(0));
    }

    @Test void preservesMetadataThatCannotBeParsed(@TempDir Path root) throws Exception {
        Path dir = root.resolve("example/textures");
        Files.createDirectories(dir);
        byte[] invalid = "{ animation: [}".getBytes(StandardCharsets.UTF_8);
        Files.write(dir.resolve("bad.png.mcmeta"), invalid);
        var info = new PackLocationInfo("test", Component.literal("test"), PackSource.BUILT_IN, Optional.empty());
        var pack = new GameResourcesFolderPack(info, root);
        try (var in = pack.getResource(PackType.CLIENT_RESOURCES,
                ResourceLocation.fromNamespaceAndPath("example", "textures/bad.png.mcmeta")).get()) {
            assertArrayEquals(invalid, in.readAllBytes());
        }
    }

    @Test void packPrecedenceAndReloadKeepEachFoldersMetadata(@TempDir Path temp) throws Exception {
        Path lowDir = temp.resolve("low/example/textures/items");
        Path highDir = temp.resolve("high/example/textures/items");
        Files.createDirectories(lowDir);
        Files.createDirectories(highDir);
        Path lowFile = lowDir.resolve("key.png.mcmeta");
        Path highFile = highDir.resolve("key.png.mcmeta");
        String lowText = "{animation:{frames:[{index:0,time:3},]}}";
        String highText = "{animation:{frames:[{index:1,time:8},[1,2],]}}";
        Files.writeString(lowFile, lowText);
        Files.writeString(highFile, highText);
        Files.write(lowDir.resolve("key.png"), new byte[] {1});
        Files.write(highDir.resolve("key.png"), new byte[] {2});
        var info = new PackLocationInfo("test", Component.literal("test"), PackSource.BUILT_IN, Optional.empty());
        var low = new GameResourcesFolderPack(info, temp.resolve("low"));
        var high = new GameResourcesFolderPack(info, temp.resolve("high"));
        var id = ResourceLocation.fromNamespaceAndPath("example", "textures/items/key.png");
        try (var manager = new net.minecraft.server.packs.resources.MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(low, high))) {
            assertEquals(1, firstFrame(manager, id));
        }
        try (var manager = new net.minecraft.server.packs.resources.MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(high, low))) {
            assertEquals(0, firstFrame(manager, id));
        }
        // A higher-priority pack may supply only metadata while the texture comes from below.
        Files.delete(highDir.resolve("key.png"));
        try (var manager = new net.minecraft.server.packs.resources.MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                List.of(new GameResourcesFolderPack(info, temp.resolve("low")), new GameResourcesFolderPack(info, temp.resolve("high"))))) {
            assertEquals(1, firstFrame(manager, id));
        }
        String reloaded = "{animation:{frames:[{index:2,time:5},]}}";
        Files.writeString(highFile, reloaded);
        try (var manager = new net.minecraft.server.packs.resources.MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                List.of(new GameResourcesFolderPack(info, temp.resolve("low")), new GameResourcesFolderPack(info, temp.resolve("high"))))) {
            assertEquals(2, firstFrame(manager, id));
        }
        assertEquals(lowText, Files.readString(lowFile));
        assertEquals(reloaded, Files.readString(highFile));
    }

    private static int firstFrame(net.minecraft.server.packs.resources.MultiPackResourceManager manager, ResourceLocation id) throws Exception {
        var resource = manager.getResource(id).orElseThrow();
        var metadata = resource.metadata().getSection(net.minecraft.client.resources.metadata.animation.AnimationMetadataSection.SERIALIZER).orElseThrow();
        List<Integer> frames = new ArrayList<>();
        metadata.forEachFrame((index, time) -> frames.add(index));
        assertEquals(1, frames.size());
        return frames.get(0);
    }

    private static void readValue(JsonReader in) throws java.io.IOException {
        switch (in.peek()) {
            case BEGIN_OBJECT -> { in.beginObject(); while (in.hasNext()) { in.nextName(); readValue(in); } in.endObject(); }
            case BEGIN_ARRAY -> { in.beginArray(); while (in.hasNext()) readValue(in); in.endArray(); }
            case STRING, NUMBER -> in.nextString();
            case BOOLEAN -> in.nextBoolean();
            case NULL -> in.nextNull();
            default -> fail("Unexpected token " + in.peek());
        }
    }
}
