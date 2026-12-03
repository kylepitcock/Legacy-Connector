package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

class MismatchedEarlyTomlTest {
    @TempDir Path temp;

    private Path jar(String file, String tomlVersion, String annotationVersion, String infoVersion, String tomlId) throws Exception {
        Path path = temp.resolve(file);
        var cw = new ClassWriter(0);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "example/LegacyMod", null, "java/lang/Object", null);
        var mod = cw.visitAnnotation("Lnet/minecraftforge/fml/common/Mod;", true);
        mod.visit("modid", "example");
        mod.visit("acceptedMinecraftVersions", annotationVersion);
        mod.visitEnd();
        cw.visitEnd();
        try (var zip = new ZipOutputStream(Files.newOutputStream(path))) {
            put(zip, "mcmod.info", ("[{\"modid\":\"example\",\"mcversion\":\"" + infoVersion + "\"}]").getBytes(StandardCharsets.UTF_8));
            String toml = "modLoader=\"javafml\"\nloaderVersion=\"[25,)\"\n[[mods]]\nmodId=\"" + tomlId + "\"\nversion=\"1\"\n"
                    + "[[dependencies." + tomlId + "]]\nmodId=\"minecraft\"\nversionRange=\"[" + tomlVersion + "]\"\n";
            put(zip, "META-INF/mods.toml", toml.getBytes(StandardCharsets.UTF_8));
            put(zip, "example/LegacyMod.class", cw.toByteArray());
        }
        return path;
    }

    private static void put(ZipOutputStream zip, String path, byte[] bytes) throws Exception {
        zip.putNextEntry(new ZipEntry(path)); zip.write(bytes); zip.closeEntry();
    }

    @Test void matchingLegacyEntrypointOverridesStray113Toml() throws Exception {
        var result = LegacyJarInspector.inspect(jar("legacy.jar", "1.13.2", "[1.12.2]", "1.12.2", "example"));
        assertNotNull(result);
        assertEquals(LegacyVersion.V1_12_2, result.version);
        assertEquals("example", result.mods.get(0).legacyId);
    }

    @Test void unrelatedOrModernEvidenceNeverOverridden() throws Exception {
        assertNull(LegacyJarInspector.inspect(jar("id.jar", "1.13.2", "[1.12.2]", "1.12.2", "other")));
        assertNull(LegacyJarInspector.inspect(jar("info.jar", "1.13.2", "[1.12.2]", "1.13.2", "example")));
        assertNull(LegacyJarInspector.inspect(jar("annotation.jar", "1.13.2", "[1.13.2]", "1.12.2", "example")));
        var modern = LegacyJarInspector.inspect(jar("modern.jar", "1.20.1", "[1.12.2]", "1.12.2", "example"));
        assertTrue(modern == null || modern.version == LegacyVersion.V1_20_1);
    }
}
