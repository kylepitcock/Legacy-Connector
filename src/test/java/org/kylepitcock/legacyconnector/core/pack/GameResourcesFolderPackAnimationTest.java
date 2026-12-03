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
    private static final String LEGACY = """
            {
              "animation": {
                "interpolate": true,
                "frametime": 60,
                "frames": [
                  {index: 0, time: 10},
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
