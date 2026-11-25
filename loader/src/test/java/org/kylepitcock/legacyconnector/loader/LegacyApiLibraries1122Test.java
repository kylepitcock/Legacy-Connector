package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

class LegacyApiLibraries1122Test {
    @Test void loadOnlyOwnedClassesWithNoAutomaticEntrypoints(@TempDir Path dir) throws Exception {
        Path mods = dir.resolve("mods");
        Path in = Files.createDirectories(mods.resolve("1.12.2/api")).resolve("example.jar");
        try (var out = new ZipOutputStream(Files.newOutputStream(in))) {
            ClassWriter cls = new ClassWriter(0);
            cls.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "test/library/Example", null, "java/lang/Object", null);
            var mod = cls.visitAnnotation("Lnet/minecraftforge/fml/common/Mod;", true);
            mod.visit("modid", "example");
            mod.visit("acceptedMinecraftVersions", "[1.12.2]");
            mod.visitEnd();
            cls.visitAnnotation("Lnet/minecraftforge/fml/common/Mod$EventBusSubscriber;", true).visitEnd();
            cls.visitEnd();
            out.putNextEntry(new ZipEntry("test/library/Example.class"));
            out.write(cls.toByteArray());
            out.closeEntry();
            out.putNextEntry(new ZipEntry("assets/example/lang/en_us.lang"));
            out.closeEntry();
        }
        var jars = new ArrayList<LegacyJar>();
        var work = dir.resolve("work");
        assertTrue(LegacyApiLibraries1122.discover(mods, work, Set.of(), jars).isEmpty());
        assertTrue(jars.isEmpty());
        var units = LegacyApiLibraries1122.discover(mods, work, Set.of("example"), jars);
        assertEquals(1, units.size());
        assertFalse(jars.getFirst().hasMods());
        assertEquals("legacyconnector_relocated/sbs_1_12_2/test/library/Example",
                SideBySide.of(units).mapClass(LegacyVersion.V1_12_2, "test/library/Example"));
        try (var zip = new ZipFile(jars.getFirst().path.toFile())) {
            assertEquals(1, zip.size());
            ClassNode node = new ClassNode();
            new ClassReader(zip.getInputStream(zip.getEntry("test/library/Example.class"))).accept(node, 0);
            assertNull(node.visibleAnnotations);
        }
    }
}
