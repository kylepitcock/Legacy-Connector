package org.kylepitcock.legacyconnector.loader.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 1.7.10+ mods shipping {@code assets/<ns>/sounds/*.ogg} without a {@code sounds.json} get a generated fallback. */
class FallbackSoundsJsonTest {
    @Test
    void synthesizesSoundsJsonWhenMissing() {
        LegacyResourceConverter conv = new LegacyResourceConverter();
        conv.accept("assets/examplemod/sounds/ng.ogg", new byte[] {1});
        conv.accept("assets/examplemod/sounds/wrench1.ogg", new byte[] {2});
        conv.accept("assets/examplemod/sounds/wrench2.ogg", new byte[] {3});
        Map<String, byte[]> out = conv.finish();

        byte[] raw = out.get("assets/examplemod/sounds.json");
        assertNotNull(raw);
        JsonObject root = JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject();
        assertTrue(root.has("ng"));
        assertTrue(root.has("wrench"));
        assertEquals("examplemod:ng", root.getAsJsonObject("ng").getAsJsonArray("sounds").get(0).getAsString());
        assertEquals(2, root.getAsJsonObject("wrench").getAsJsonArray("sounds").size());
    }

    @Test
    void preservesExistingSoundsJsonWhenPresent() {
        LegacyResourceConverter conv = new LegacyResourceConverter();
        conv.accept("assets/examplemod/sounds/ng.ogg", new byte[] {1});
        conv.accept("assets/examplemod/sounds.json", "{\"custom\":{\"sounds\":[\"examplemod:ng\"]}}".getBytes(StandardCharsets.UTF_8));
        Map<String, byte[]> out = conv.finish();

        JsonObject root = JsonParser.parseString(new String(out.get("assets/examplemod/sounds.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertTrue(root.has("custom"));
        assertEquals(1, root.size());
    }
}
