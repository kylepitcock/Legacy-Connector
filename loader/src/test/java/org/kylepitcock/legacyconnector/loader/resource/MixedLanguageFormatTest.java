package org.kylepitcock.legacyconnector.loader.resource;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;

class MixedLanguageFormatTest {
    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    @Test void mergesLegacyKeysAlongsideJsonRegardlessOfArchiveOrder() {
        for (boolean langFirst : new boolean[] {true, false}) {
            var converter = new LegacyResourceConverter(LegacyVersion.V1_12_2);
            String langPath = "assets/example/lang/en_US.lang";
            String jsonPath = "assets/example/lang/en_us.json";
            byte[] lang = bytes("item.example:thing.name=Legacy label\nshared=Old\n");
            byte[] json = bytes("{\"item.example.thing\":\"Modern label\",\"shared\":\"JSON\"}");
            if (langFirst) { converter.accept(langPath, lang); converter.accept(jsonPath, json); }
            else { converter.accept(jsonPath, json); converter.accept(langPath, lang); }
            var output = converter.finish().get(jsonPath);
            assertNotNull(output);
            var merged = JsonParser.parseString(new String(output, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("Legacy label", merged.get("item.example:thing.name").getAsString());
            assertEquals("Modern label", merged.get("item.example.thing").getAsString());
            assertEquals("JSON", merged.get("shared").getAsString());
        }
    }

    @Test void malformedSuppliedJsonIsNotSilentlyReplaced() {
        String path = "assets/example/lang/en_us.json";
        byte[][] malformed = {
                bytes("{bad json"),
                bytes("{unquoted: \"value\"}"),
                bytes("{/* comment */ \"key\": \"value\"}"),
                bytes("{\"key\": \"value\"} trailing"),
                bytes("{\"key\":\"line\nbreak\"}"),
                bytes("{\"key\":\"raw\ttab\"}"),
                bytes("{\"key\":\"bad\\x\"}"),
                bytes("{\"key\":\"bad\\u12x4\"}"),
                bytes("{\"key\":TRUE}"),
                bytes("{\"key\":fAlse}"),
                bytes("{\"key\":nULl}"),
                new byte[] {'{', '"', 'k', '"', ':', '"', (byte) 0xc3, 0x28, '"', '}'},
        };
        for (byte[] input : malformed) {
            var converter = new LegacyResourceConverter(LegacyVersion.V1_12_2);
            converter.accept(path, input);
            converter.accept("assets/example/lang/en_us.lang", bytes("legacy=label\n"));
            assertArrayEquals(input, converter.finish().get(path));
        }
    }

    @Test void escapedControlCharactersAndQuotesRemainValid() {
        var converter = new LegacyResourceConverter(LegacyVersion.V1_12_2);
        String path = "assets/example/lang/en_us.json";
        converter.accept(path, bytes("{\"escaped\":\"line\\nquote\\\"\\u0021\",\"valid\":true,\"absent\":null}"));
        converter.accept("assets/example/lang/en_us.lang", bytes("legacy=label\n"));
        var json = JsonParser.parseString(new String(converter.finish().get(path), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("line\nquote\"!", json.get("escaped").getAsString());
        assertEquals("label", json.get("legacy").getAsString());
    }

    @Test void duplicateNamesArePreservedWithoutRewritingEvenInNestedObjects() {
        String path = "assets/example/lang/en_us.json";
        for (String json : new String[] {
                "{\"key\":\"first\",\"key\":\"last\"}",
                "{\"component\":{\"text\":\"first\",\"text\":\"last\"}}",
                "{\"component\":[{\"text\":\"first\",\"text\":\"last\"}]}",
                "{\"key\":\"first\",\"\\u006bey\":\"last\"}",
        }) {
            var converter = new LegacyResourceConverter(LegacyVersion.V1_12_2);
            byte[] original = bytes(json);
            converter.accept(path, original);
            converter.accept("assets/example/lang/en_us.lang", bytes("legacy=label\n"));
            assertArrayEquals(original, converter.finish().get(path));
        }
    }

    @Test void identicalNamesInSeparateObjectsDoNotBlockTheMerge() {
        String path = "assets/example/lang/en_us.json";
        var converter = new LegacyResourceConverter(LegacyVersion.V1_12_2);
        converter.accept(path, bytes("{\"one\":{\"text\":\"a\"},\"two\":{\"text\":\"b\"}}"));
        converter.accept("assets/example/lang/en_us.lang", bytes("legacy=label\n"));
        var result = JsonParser.parseString(new String(converter.finish().get(path), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("label", result.get("legacy").getAsString());
    }
}
