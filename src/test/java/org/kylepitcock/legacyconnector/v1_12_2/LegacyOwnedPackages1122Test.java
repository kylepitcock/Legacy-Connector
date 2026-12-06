package org.kylepitcock.legacyconnector.v1_12_2;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LegacyOwnedPackages1122Test {
    @Test
    void discoversActualJarAndDirectoryEntries(@TempDir java.nio.file.Path temp) throws Exception {
        var jar = temp.resolve("example.jar");
        try (var out = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(jar))) {
            for (String entry : List.of("a/b/First.class", "a/b/Second.class", "a/c/Third.class", "a/c/data.json")) {
                out.putNextEntry(new java.util.zip.ZipEntry(entry));
                out.write(1);
                out.closeEntry();
            }
        }
        assertEquals(List.of("a.b", "a.b", "a.c"), LegacyModContainer1122.mcc$ownedPackages(jar));
        var folder = temp.resolve("folder");
        java.nio.file.Files.createDirectories(folder.resolve("a/b"));
        java.nio.file.Files.write(folder.resolve("a/b/First.class"), new byte[]{1});
        assertEquals(List.of("a.b"), LegacyModContainer1122.mcc$ownedPackages(folder));
    }
    @Test
    void classEntriesYieldPackagesInDiscoveryOrder() {
        var packages = new ArrayList<String>();
        LegacyModContainer1122.addPackage(packages, "com/example/mod/Command.class");
        LegacyModContainer1122.addPackage(packages, "com/example/mod/Command$Inner.class");
        LegacyModContainer1122.addPackage(packages, "com/example/other/Command.class");
        LegacyModContainer1122.addPackage(packages, "META-INF/versions/9/com/example/Foo.class");
        LegacyModContainer1122.addPackage(packages, "com/example/mod/data.json");
        LegacyModContainer1122.addPackage(packages, "NoPackage.class");
        assertEquals(List.of("com.example.mod", "com.example.mod", "com.example.other"), List.copyOf(packages));
    }
}
