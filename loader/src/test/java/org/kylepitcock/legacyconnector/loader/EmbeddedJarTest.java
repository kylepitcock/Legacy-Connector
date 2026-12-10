package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EmbeddedJarTest {
    @Test
    void assemblesTheCoremodApiJars(@TempDir Path dir) throws Exception {
        for (String version : new String[] {"1.7.10", "1.6.4", "1.12.2"}) {
            EmbeddedJar api = EmbeddedJar.find("/META-INF/legacyconnector/coremod-api/" + version);
            assertNotNull(api, version);
            Path jar = dir.resolve(version + ".jar");
            api.extract(jar);
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                assertNotNull(zip.getEntry("net/minecraft/launchwrapper/LaunchClassLoader.class"), version);
            }
            assertArrayEquals(Files.readAllBytes(jar), api.bytes(), "the same bytes every time");
        }
    }

    @Test
    void absentWhenTheBuildDoesNotCarryIt() throws Exception {
        assertNull(EmbeddedJar.find("/META-INF/legacyconnector/runtime"));
    }
}
