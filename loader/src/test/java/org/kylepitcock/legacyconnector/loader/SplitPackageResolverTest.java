package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.module.Configuration;
import java.lang.module.ModuleFinder;
import java.lang.module.ResolutionException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SplitPackageResolverTest {
    private static Path jar(Path dir, String name, String... entries) throws IOException {
        Path p = dir.resolve(name);
        try (OutputStream o = Files.newOutputStream(p); ZipOutputStream z = new ZipOutputStream(o)) {
            for (String e : entries) {
                z.putNextEntry(new ZipEntry(e));
                z.write(new byte[] {1});
                z.closeEntry();
            }
        }
        return p;
    }

    private static Path moduleJar(Path dir, String fileName, String moduleName, String... entries) throws IOException {
        Path path = dir.resolve(fileName);
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().putValue("Automatic-Module-Name", moduleName);
        try (OutputStream output = Files.newOutputStream(path);
                ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("META-INF/MANIFEST.MF"));
            manifest.write(zip);
            zip.closeEntry();
            for (String entry : entries) {
                zip.putNextEntry(new ZipEntry(entry));
                zip.write(new byte[] {1});
                zip.closeEntry();
            }
        }
        return path;
    }

    private static Configuration resolveModules(List<Path> jars) {
        ModuleFinder finder = ModuleFinder.of(jars.toArray(Path[]::new));
        Set<String> roots = new HashSet<>();
        finder.findAll().forEach(module -> roots.add(module.descriptor().name()));
        return ModuleLayer.boot().configuration().resolve(ModuleFinder.of(), finder, roots);
    }

    @Test
    void hostProvidedPackagesAreDropped() {
        assertTrue(SplitPackageResolver.droppedWith("org/openjdk/nashorn/api/scripting", Set.of()));
        assertTrue(SplitPackageResolver.droppedWith("org/openjdk/nashorn/internal/objects", Set.of()));
        assertTrue(SplitPackageResolver.droppedWith("some/lib", Set.of("some/lib")));
        assertFalse(SplitPackageResolver.droppedWith("some/lib", Set.of("other/lib")));
        assertFalse(SplitPackageResolver.droppedWith("com/example/mod", Set.of()));
    }

    @Test
    void bundledNashornIsStrippedFromTheLegacyJarAndNotShared(@TempDir Path dir) throws IOException {
        Path mod = jar(dir, "huaji.jar", "org/openjdk/nashorn/api/scripting/NashornScriptEngineFactory.class", "com/example/Mod.class");
        Path other = jar(dir, "other.jar", "com/other/Thing.class");
        Path cache = Files.createDirectory(dir.resolve("cache"));
        SplitPackageResolver.Outcome out = SplitPackageResolver.resolve(List.of(mod, other), cache);
        assertNotNull(out.sharedLibrary());
        try (ZipFile z = new ZipFile(out.jars().get(0).toFile())) {
            assertNull(z.getEntry("org/openjdk/nashorn/api/scripting/NashornScriptEngineFactory.class"));
            assertNotNull(z.getEntry("com/example/Mod.class"));
        }
        try (ZipFile z = new ZipFile(out.sharedLibrary().toFile())) {
            assertNull(z.getEntry("org/openjdk/nashorn/api/scripting/NashornScriptEngineFactory.class"));
        }
        assertEquals(other, out.jars().get(1));
    }

    @Test
    void nativeModPackageConflictIsMergedBeforeAutomaticModulesResolve(@TempDir Path dir) throws IOException {
        Path connector = moduleJar(dir, "legacyconnector.jar", "legacyconnector", "net/minecraftforge/network/NetworkDirection.class");
        Path aeroie = moduleJar(dir, "AeroIE-1.1.0.jar", "vsie",
                "net/minecraftforge/network/NetworkEvent.class", "net/minecraftforge/network/NetworkEvent$Context.class");
        Path createUltimine = moduleJar(dir, "createultimine.jar", "createultimine", "com/example/createultimine/Mod.class");
        List<Path> originalModules = List.of(connector, aeroie, createUltimine);
        assertThrows(ResolutionException.class, () -> resolveModules(originalModules));

        Set<String> overlaps = SplitPackageResolver.findConflicts(connector, List.of(aeroie, createUltimine)).packages();
        assertEquals(Set.of("net/minecraftforge/network"), overlaps);

        Path cache = Files.createDirectory(dir.resolve("cache"));
        SplitPackageResolver.Outcome outcome = SplitPackageResolver.resolve(
                originalModules, cache, Set.of(), Set.copyOf(List.of(connector, aeroie)));

        assertNotNull(outcome.sharedLibrary());
        try (ZipFile strippedConnector = new ZipFile(outcome.jars().get(0).toFile());
                ZipFile strippedAeroie = new ZipFile(outcome.jars().get(1).toFile());
                ZipFile shared = new ZipFile(outcome.sharedLibrary().toFile())) {
            assertNull(strippedConnector.getEntry("net/minecraftforge/network/NetworkDirection.class"));
            assertNull(strippedAeroie.getEntry("net/minecraftforge/network/NetworkEvent.class"));
            assertNull(strippedAeroie.getEntry("net/minecraftforge/network/NetworkEvent$Context.class"));
            assertNotNull(shared.getEntry("net/minecraftforge/network/NetworkDirection.class"));
            assertNotNull(shared.getEntry("net/minecraftforge/network/NetworkEvent.class"));
            assertNotNull(shared.getEntry("net/minecraftforge/network/NetworkEvent$Context.class"));
        }
        assertDoesNotThrow(() -> resolveModules(List.of(
                outcome.jars().get(0), outcome.jars().get(1), outcome.jars().get(2), outcome.sharedLibrary())));
    }

    @Test
    void serviceFileLosesProvidersThatMoved() {
        byte[] file = String.join(System.lineSeparator(), "# comment", "a.moved.Impl", "b.kept.Other").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String kept = new String(SplitPackageResolver.withoutProviders(file, Set.of("a/moved")), java.nio.charset.StandardCharsets.UTF_8);
        assertFalse(kept.contains("a.moved.Impl"));
        assertTrue(kept.contains("b.kept.Other"));
        assertNull(SplitPackageResolver.withoutProviders("a.moved.Impl".getBytes(java.nio.charset.StandardCharsets.UTF_8), Set.of("a/moved")));
    }

    @Test
    void packagesWithoutACommonClassStayInTheOwnersJar(@TempDir Path dir) throws IOException {
        Path big = jar(dir, "big.jar", "shadows/Main.class", "shadows/Holders.class", "shadows/ench/Module.class", "api/shared/Api.class");
        Path small = jar(dir, "small.jar", "shadows/Fix.class", "api/shared/Api.class");
        Path cache = Files.createDirectory(dir.resolve("cache"));
        SplitPackageResolver.Outcome out = SplitPackageResolver.resolve(List.of(big, small), cache);
        assertEquals(Set.of("api/shared"), out.sharedPackages());
        try (ZipFile owner = new ZipFile(out.jars().get(0).toFile()); ZipFile donor = new ZipFile(out.jars().get(1).toFile())) {
            assertNotNull(owner.getEntry("shadows/Holders.class"));
            assertNotNull(owner.getEntry("shadows/Fix.class"));
            assertNull(donor.getEntry("shadows/Fix.class"));
        }
    }
}
