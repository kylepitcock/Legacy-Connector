package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProofCachePruneTest {
    @Test void keepingAnOrdinaryCachedTranslationDuringScratchRunSurvivesActualPrune(@TempDir Path temp) throws Exception {
        Path cache = Files.createDirectory(temp.resolve("cache"));
        Path jar = cache.resolve("target.jar");
        var files = LegacyModLocator.sharedParts(jar);
        for (var entry : files.entrySet()) Files.writeString(entry.getValue(), entry.getKey());
        Path unrelated = Files.writeString(cache.resolve("unrelated.jar"), "stale");
        var keep = new HashSet<Path>();
        LegacyModLocator.retainCachedTranslation(jar, keep);
        LegacyModLocator.pruneCache(cache, keep);
        for (var entry : files.entrySet()) assertEquals(entry.getKey(), Files.readString(entry.getValue()));
        assertFalse(Files.exists(unrelated));
    }
}
