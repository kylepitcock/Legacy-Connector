package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.kylepitcock.legacyconnector.loader.shim.ShimIndex;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

/** A legacy reference counts as belonging to a required modern mod by package root, so a class the modern jar lacks is reported instead of silently "linked". */
class ModernLibrariesTest {
    private static ModernLibraries ccl() {
        Set<String> pkgs = Set.of("codechicken/lib", "codechicken/lib/vec", "codechicken/lib/render/buffer");
        return new ModernLibraries(Map.of("codechickenlib", new ModernLibraries.Lib("codechickenlib", Path.of("ccl.jar"), pkgs)));
    }

    @Test
    void commonRootNeedsTwoSegments() {
        assertEquals("codechicken/lib", ModernLibraries.commonRoot(Set.of("codechicken/lib", "codechicken/lib/vec")));
        assertNull(ModernLibraries.commonRoot(Set.of("a/b", "c/d")));
        assertNull(ModernLibraries.commonRoot(Set.of("a/b", "a/c")));
    }

    @Test
    void packageOfTheLegacyOnlyClassBelongsToTheLibrary() {
        ModernLibraries libs = ccl();
        assertEquals("codechickenlib", libs.ownerOfPackage("codechicken/lib/vec/Vector3").id());
        // a package the modern jar does not have, under its root: still the library's API
        assertEquals("codechickenlib", libs.ownerOfPackage("codechicken/lib/block/property/unlisted/UnlistedGenericTile").id());
        assertNull(libs.ownerOfPackage("cofh/core/Thing"));
        assertNull(libs.ownerOfPackage("codechicken/nei/Foo"));
        assertNull(libs.restrictedTo(Set.of("other")).ownerOfPackage("codechicken/lib/vec/Vector3"));
    }

    @Test
    void aBridgePlaceholderStillReportsTheClassMissingFromTheRequiredLibrary(@TempDir Path directory) throws IOException {
        Path jar = directory.resolve("modern.jar");
        String existing = "example/api/Present";
        String removed = "example/api/Removed";
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, existing, null, "java/lang/Object", null);
        writer.visitEnd();
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(jar))) {
            zip.putNextEntry(new ZipEntry(existing + ".class"));
            zip.write(writer.toByteArray());
            zip.closeEntry();
        }
        LegacyVersion version = LegacyVersion.V1_12_2;
        Hierarchy hierarchy = new Hierarchy(new ShimIndex(Map.of()), null, Map.of(), version);
        hierarchy.requiredLibraries(new ModernLibraries(Map.of("library", new ModernLibraries.Lib("library", jar, Set.of("example/api")))));
        LinkReport report = new LinkReport();
        report.stubbed(version.synthPrefix() + existing, "run()V", "caller/One");
        report.stubbed(version.synthPrefix() + removed, "run()V", "caller/One");
        report.stubbed(version.synthPrefix() + removed, "other()V", "caller/Two");
        report.stubbed(version.synthPrefix() + "another/lib/Missing", "run()V", "caller/One");
        report.stubbed(version.shimPrefix() + "example/api/Manual", "run()V", "caller/One");
        report.checkBridgedLibraries(hierarchy);
        assertEquals(Map.of("library", 1), report.missingRequiredLibs());
        assertEquals(Map.of(removed, Set.of("caller/One", "caller/Two")), report.missingRequiredLibClasses);
    }
}
