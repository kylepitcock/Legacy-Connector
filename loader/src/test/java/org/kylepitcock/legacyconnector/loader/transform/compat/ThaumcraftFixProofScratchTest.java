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
}
