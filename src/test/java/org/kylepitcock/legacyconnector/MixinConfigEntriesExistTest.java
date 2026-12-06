package org.kylepitcock.legacyconnector;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** A mixin config that names a class the tree does not have stops the game at startup; cherry-picks and merges of the configs can leave one behind. */
class MixinConfigEntriesExistTest {
    @Test
    void everyListedMixinHasASourceFile() throws IOException {
        Path resources = Path.of("src/main/resources");
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(resources)) {
            for (Path config : files.filter(p -> p.getFileName().toString().endsWith(".mixins.json")).toList()) {
                JsonObject json = JsonParser.parseString(Files.readString(config)).getAsJsonObject();
                String pkg = json.get("package").getAsString().replace('.', '/');
                for (String key : List.of("mixins", "client", "server")) {
                    if (!json.has(key)) continue;
                    JsonArray list = json.getAsJsonArray(key);
                    for (var entry : list) {
                        Path source = Path.of("src/main/java", pkg, entry.getAsString().replace('.', '/') + ".java");
                        if (!Files.exists(source)) missing.add(config.getFileName() + ": " + entry.getAsString());
                    }
                }
            }
        }
        assertTrue(missing.isEmpty(), "mixin configs list classes without source: " + missing);
    }
}
