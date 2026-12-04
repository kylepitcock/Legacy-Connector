package legacyconnector.v1_12_2.net.minecraft.client.resources;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModResourceLookupTest {
    @TempDir Path root;

    @Test void modelPriorityAndNormalizedFallbackRemainOrdered() throws Exception {
        List<String> probes = new ArrayList<>();
        Function<String[], Path> resolver = parts -> { String path = String.join("/", parts); probes.add(path); return root.resolve(path); };
        Path raw = root.resolve("legacyconnector_raw/assets/test/models/Thing.json");
        Path normalized = root.resolve("legacyconnector_raw/assets/test/models/thing.json");
        Path regular = root.resolve("assets/test/models/Thing.json");
        Files.createDirectories(raw.getParent()); Files.createDirectories(regular.getParent());
        Files.writeString(raw, "raw"); Files.writeString(normalized, "normalized"); Files.writeString(regular, "regular");
        assertEquals(raw, SimpleReloadableResourceManager.findModResource(resolver, "test", "models/Thing.json", "models/thing.json"));
        Files.delete(raw); probes.clear();
        assertEquals(normalized, SimpleReloadableResourceManager.findModResource(resolver, "test", "models/Thing.json", "models/thing.json"));
        assertEquals(List.of("legacyconnector_raw/assets/test/models/Thing.json", "legacyconnector_raw/assets/test/models/thing.json"), probes);
        Files.delete(normalized);
        assertEquals(regular, SimpleReloadableResourceManager.findModResource(resolver, "test", "models/Thing.json", "models/thing.json"));
    }

    @Test void normalizedMissIsProbedOnceAndFilesAppearImmediately() throws Exception {
        List<String> probes = new ArrayList<>();
        Function<String[], Path> resolver = parts -> { String path = String.join("/", parts); probes.add(path); return root.resolve(path); };
        String path = "textures/blocks/test.png.mcmeta";
        assertNull(SimpleReloadableResourceManager.findModResource(resolver, "test", path, path));
        assertEquals(List.of("assets/test/" + path), probes);
        Path created = root.resolve("assets/test/" + path); Files.createDirectories(created.getParent()); Files.writeString(created, "{}");
        assertEquals(created, SimpleReloadableResourceManager.findModResource(resolver, "test", path, path));
        Files.delete(created);
        assertNull(SimpleReloadableResourceManager.findModResource(resolver, "test", path, path));
    }
}
