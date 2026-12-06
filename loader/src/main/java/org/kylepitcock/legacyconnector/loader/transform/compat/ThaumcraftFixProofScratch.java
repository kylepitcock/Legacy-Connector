package org.kylepitcock.legacyconnector.loader.transform.compat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import org.slf4j.LoggerFactory;

/** A process-owned translation used to recheck cached Thaumcraft classes without rewriting the cache. */
public final class ThaumcraftFixProofScratch {
    private ThaumcraftFixProofScratch() {}

    public static Path create(Path gameDir, Path cached) throws IOException {
        Path root = gameDir.resolve(".legacyconnector").resolve("proof-scratch");
        Files.createDirectories(root);
        Path dir = Files.createTempDirectory(root, "thaumcraft-");
        try {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> remove(dir), "Legacy Connector proof scratch cleanup"));
        } catch (RuntimeException e) {
            remove(dir);
            throw new IOException("Could not register proof scratch cleanup", e);
        }
        return dir.resolve(cached.getFileName());
    }

    /** After a scratch failure, only use a complete existing cache entry; never call it fresh evidence. */
    public static boolean canUseCached(Path scratch, Path cached, Path source, java.util.Set<Path> rebuilt) {
        if (scratch == null || !Files.isRegularFile(cached)
                || !Files.isRegularFile(cached.resolveSibling(cached.getFileName() + ".synth.txt"))) return false;
        rebuilt.remove(source);
        return true;
    }

    static void remove(Path dir) {
        if (!Files.exists(dir)) return;
        try (var files = Files.walk(dir)) {
            for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        } catch (IOException e) {
            LoggerFactory.getLogger("Legacy Connector").warn("Could not remove owned proof scratch directory {}", dir, e);
        }
    }
}
