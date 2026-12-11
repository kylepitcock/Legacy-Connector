package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuarantineTest {
    @Test
    void entryAppliesOnlyToTheJarItWasWrittenFor(@TempDir Path dir) throws Exception {
        Path mods = Files.createDirectories(dir.resolve("mods"));
        Path jarFile = mods.resolve("tc.jar");
        Files.write(jarFile, new byte[] {1, 2, 3});
        Files.createDirectories(dir.resolve(".legacyconnector"));
        Files.writeString(dir.resolve(".legacyconnector").resolve(Quarantine.FILE),
                "tcon\ttc.jar\t3\tIllegalStateException: boom\nbad line\n# note\n");
        Map<String, Quarantine.Entry> entries = Quarantine.read(dir);
        assertEquals(1, entries.size());
        LegacyJar jar = new LegacyJar(jarFile);
        jar.version = LegacyVersion.V1_20_1;
        LegacyModDecl mod = new LegacyModDecl();
        mod.legacyId = "tcon";
        jar.mods.add(mod);
        assertNotNull(Quarantine.matching(entries, jar));
        Files.write(jarFile, new byte[] {1, 2, 3, 4}); // a new version of the mod
        assertNull(Quarantine.matching(entries, jar));
    }
}
