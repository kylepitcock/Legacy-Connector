package org.kylepitcock.legacyconnector.loader.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyModDecl;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;

class TinkersApiRelocation1122Test {
    private static LegacyJar jar(Path path, String id, LegacyVersion version) throws IOException {
        Files.writeString(path, "x");
        LegacyJar jar = new LegacyJar(path);
        jar.version = version;
        LegacyModDecl mod = new LegacyModDecl();
        mod.legacyId = id;
        jar.mods.add(mod);
        return jar;
    }

    @Test
    void movesTheOriginalJarToTheApiFolderWhenModernFoundryIsInstalled(@TempDir Path mods) throws IOException {
        LegacyJar tinkers = jar(mods.resolve("TConstruct-1.12.2.jar"), "tconstruct", LegacyVersion.V1_12_2);
        LegacyJar other = jar(mods.resolve("Other.jar"), "other", LegacyVersion.V1_12_2);
        List<LegacyJar> legacy = new ArrayList<>(List.of(tinkers, other));

        TinkersApiRelocation1122.apply(mods, legacy, Set.of("modernfoundry"));

        assertEquals(List.of(other), legacy);
        assertTrue(Files.exists(mods.resolve("1.12.2/api/TConstruct-1.12.2.jar")));
        assertFalse(Files.exists(mods.resolve("TConstruct-1.12.2.jar")));
    }

    @Test
    void leavesTheJarAloneWithoutModernFoundryOrForOtherVersions(@TempDir Path mods) throws IOException {
        LegacyJar tinkers = jar(mods.resolve("TConstruct-1.12.2.jar"), "tconstruct", LegacyVersion.V1_12_2);
        LegacyJar old = jar(mods.resolve("TConstruct-1.7.10.jar"), "TConstruct", LegacyVersion.V1_7_10);
        List<LegacyJar> legacy = new ArrayList<>(List.of(tinkers, old));

        TinkersApiRelocation1122.apply(mods, legacy, Set.of());
        assertEquals(2, legacy.size());

        TinkersApiRelocation1122.apply(mods, legacy, Set.of("modernfoundry"));
        assertEquals(List.of(old), legacy);
        assertTrue(Files.exists(mods.resolve("TConstruct-1.7.10.jar")));
    }

    @Test
    void keepsAnExistingApiCopyAndStillSkipsTheJar(@TempDir Path mods) throws IOException {
        Files.createDirectories(mods.resolve("1.12.2/api"));
        Files.writeString(mods.resolve("1.12.2/api/TConstruct-1.12.2.jar"), "api");
        LegacyJar tinkers = jar(mods.resolve("TConstruct-1.12.2.jar"), "tconstruct", LegacyVersion.V1_12_2);
        List<LegacyJar> legacy = new ArrayList<>(List.of(tinkers));

        TinkersApiRelocation1122.apply(mods, legacy, Set.of("modernfoundry"));

        assertTrue(legacy.isEmpty());
        assertEquals("api", Files.readString(mods.resolve("1.12.2/api/TConstruct-1.12.2.jar")));
    }

    @Test
    void movesTheOldMantleToo_whenAModernMantleAndTinkersAreInstalled(@TempDir Path mods) throws IOException {
        LegacyJar tinkers = jar(mods.resolve("TConstruct-1.12.2.jar"), "tconstruct", LegacyVersion.V1_12_2);
        LegacyJar mantle = jar(mods.resolve("Mantle-1.12.jar"), "mantle", LegacyVersion.V1_12_2);
        LegacyJar mantleOld = jar(mods.resolve("Mantle-1.7.10.jar"), "mantle", LegacyVersion.V1_7_10);
        List<LegacyJar> legacy = new ArrayList<>(List.of(tinkers, mantle, mantleOld));

        TinkersApiRelocation1122.apply(mods, legacy, Set.of("tconstruct", "mantle"));

        assertEquals(List.of(mantleOld), legacy);
        assertTrue(Files.exists(mods.resolve("1.12.2/api/Mantle-1.12.jar")));
        assertTrue(Files.exists(mods.resolve("Mantle-1.7.10.jar")));
    }
}
