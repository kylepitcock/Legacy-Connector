package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.kylepitcock.legacyconnector.loader.LegacyJarInspector;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;

/** Uses the owner's unmodified jars only when explicitly supplied. */
@EnabledIfEnvironmentVariable(named = "LC_THAUMCRAFT_MODS", matches = ".+")
class ThaumcraftFixCoreCaptureTest {
    @Test void capturesOriginalCoreAndRecordsItsActualWorldgenTransform(@TempDir Path temp) throws Exception {
        var mods = Path.of(System.getenv("LC_THAUMCRAFT_MODS"));
        var runtime = Path.of(System.getenv("LC_TEST_RUNTIME_CLASSES"));
        var fix = LegacyJarInspector.inspect(mods.resolve("ThaumcraftFix-1.12.2-1.1.11.jar"));
        var thaum = LegacyJarInspector.inspect(mods.resolve("Thaumcraft-1.12.2-6.1.BETA26.jar"));
        org.kylepitcock.legacyconnector.loader.transform.compat.ThaumcraftFixCoreEvidence.clearNotification();
        assertNotNull(fix); assertNotNull(thaum); assertTrue(Files.isDirectory(runtime));
        LegacyVersion.setBridgedRoots(List.of("zone/rong/mixinbooter/"));
        LegacyCoreModTransformers staged;
        try {
            staged = LegacyCoreModTransformers.load(List.of(fix, thaum), temp, temp, "SERVER", runtime,
                    LegacyVersion.V1_12_2, null, true,
                    org.kylepitcock.legacyconnector.loader.transform.compat.ThaumcraftFixCoreEvidence::captureClass,
                    org.kylepitcock.legacyconnector.loader.transform.compat.ThaumcraftFixCoreEvidence::captureLate);
        } finally {
            LegacyVersion.setBridgedRoots(List.of());
        }
        assertFalse(staged.isEmpty(), "original TransformerExecutor must be constructed");
        assertTrue(staged.mixinRequests().stream().anyMatch(r -> r.owner().equals(fix.path) && r.configuration().equals("mixin/vanilla.json")));
        assertEquals(14, staged.mixinRequests().stream().filter(r -> r.owner().equals(fix.path)).count());
        staged.observeOnly(site -> site.owner().equals(fix.path) && site.targetOwner().equals(thaum.path)
                && site.transformer().equals("thecodex6824.thaumcraftfix.core.TransformerExecutor")
                && site.className().startsWith("thaumcraft.common.world."));
        String target = "thaumcraft/common/world/ThaumcraftWorldGenerator";
        byte[] before;
        try (var jar = new JarFile(thaum.path.toFile())) {
            before = jar.getInputStream(jar.getJarEntry(target + ".class")).readAllBytes();
        }
        var after = staged.apply(thaum.path, target, before);
        assertFalse(java.util.Arrays.equals(before, after), "original callback must change this class");
        var matching = staged.transformEvidence().stream().filter(e -> e.owner().equals(fix.path) && e.targetOwner().equals(thaum.path)
                && e.transformer().equals("thecodex6824.thaumcraftfix.core.TransformerExecutor")
                && e.className().equals(target.replace('/', '.'))).toList();
        assertEquals(1, matching.size());
        assertEquals(LegacyCoreModTransformers.TransformEvidence.Status.CHANGED, matching.getFirst().status());
        assertNotEquals(matching.getFirst().inputSha256(), matching.getFirst().outputSha256());
        assertEquals(matching.getFirst().outputSha256(), matching.getFirst().finalRawSha256());
        assertSame(after, staged.apply(thaum.path, target, before));
        assertEquals(1, staged.transformEvidence().stream().filter(e -> e.className().equals(target.replace('/', '.'))).count());
        String aura = "thaumcraft/common/world/aura/AuraHandler";
        byte[] auraBytes;
        try (var jar = new JarFile(thaum.path.toFile())) {
            auraBytes = jar.getInputStream(jar.getJarEntry(aura + ".class")).readAllBytes();
        }
        assertFalse(java.util.Arrays.equals(auraBytes, staged.apply(thaum.path, aura, auraBytes)));
        assertTrue(staged.transformEvidence().stream().anyMatch(e -> e.className().equals(aura.replace('/', '.'))
                && e.owner().equals(fix.path) && e.status() == LegacyCoreModTransformers.TransformEvidence.Status.CHANGED));
        byte[] invalid = {0, 1, 2, 3};
        assertArrayEquals(invalid, staged.apply(thaum.path, target, invalid));
        assertTrue(staged.transformEvidence().stream().anyMatch(e -> e.className().equals(target.replace('/', '.'))
                && e.status() == LegacyCoreModTransformers.TransformEvidence.Status.FAILED && e.outputSha256() == null));
        var bound = temp.resolve("translated-fix.jar");
        org.kylepitcock.legacyconnector.loader.transform.compat.ThaumcraftFixCoreEvidence.bindNotification(bound);
        assertThrows(IllegalStateException.class, () -> org.kylepitcock.legacyconnector.loader.transform.compat.ThaumcraftFixCoreEvidence.notifyOnce(temp.resolve("wrong.jar").toString()));
        org.kylepitcock.legacyconnector.loader.transform.compat.ThaumcraftFixCoreEvidence.notifyOnce(bound.toString());
        assertThrows(IllegalStateException.class, () -> org.kylepitcock.legacyconnector.loader.transform.compat.ThaumcraftFixCoreEvidence.notifyOnce(bound.toString()));
    }
}
