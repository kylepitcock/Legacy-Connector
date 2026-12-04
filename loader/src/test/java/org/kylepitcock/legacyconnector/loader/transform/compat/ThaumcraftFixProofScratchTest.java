package org.kylepitcock.legacyconnector.loader.transform.compat;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ThaumcraftFixProofScratchTest {
    @Test void perProcessOutputKeepsCachedJarAndOtherSessionsUntouched(@TempDir Path temp) throws Exception {
        Path cached = Files.writeString(temp.resolve("cached.jar"), "cached");
        Path first = ThaumcraftFixProofScratch.create(temp, cached);
        Path second = ThaumcraftFixProofScratch.create(temp, cached);
        assertNotEquals(first.getParent(), second.getParent());
        assertEquals(cached.getFileName(), first.getFileName());
        Files.writeString(first, "fresh");
        Files.writeString(second, "other session");
        ThaumcraftFixProofScratch.remove(first.getParent());
        assertFalse(Files.exists(first));
        assertEquals("cached", Files.readString(cached));
        assertEquals("other session", Files.readString(second));
        ThaumcraftFixProofScratch.remove(second.getParent());
    }

    @Test void failedScratchCanOnlyFallBackToCompleteCachedArtifact(@TempDir Path temp) throws Exception {
        Path cached = Files.writeString(temp.resolve("cached.jar"), "cached content");
        Path scratch = ThaumcraftFixProofScratch.create(temp, cached);
        Path source = temp.resolve("source.jar");
        var rebuilt = new java.util.HashSet<>(java.util.Set.of(source));
        assertFalse(ThaumcraftFixProofScratch.canUseCached(null, cached, source, rebuilt));
        assertFalse(ThaumcraftFixProofScratch.canUseCached(scratch, cached, source, rebuilt));
        Path demand = Files.writeString(temp.resolve("cached.jar.synth.txt"), "demand");
        try {
            throw new java.io.IOException("injected scratch translation failure");
        } catch (java.io.IOException failure) {
            assertTrue(ThaumcraftFixProofScratch.canUseCached(scratch, cached, source, rebuilt));
            assertEquals("cached content", Files.readString(cached));
            var observation = new org.kylepitcock.legacyconnector.loader.transform.LegacyCoreModTransformers.TransformEvidence(
                    source, source, "executor", "target", "input", "output",
                    org.kylepitcock.legacyconnector.loader.transform.LegacyCoreModTransformers.TransformEvidence.Status.CHANGED, "output");
            assertFalse(org.kylepitcock.legacyconnector.loader.transform.CoremodEvidenceFile.write(
                    temp.resolve("proof.tsv"), java.util.List.of(observation), java.util.Map.of(), rebuilt));
        }
        Files.delete(demand);
        assertFalse(ThaumcraftFixProofScratch.canUseCached(scratch, cached, source, rebuilt));
        ThaumcraftFixProofScratch.remove(scratch.getParent());
    }
}
