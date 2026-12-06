package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Properties;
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

    @Test void loadForgeApiPackagesOutsideTheModEntrypointPackage(@TempDir Path dir) throws Exception {
        Path mods = dir.resolve("mods");
        Path api = Files.createDirectories(mods.resolve("1.12.2/api")).resolve("example.jar");
        try (var out = new ZipOutputStream(Files.newOutputStream(api))) {
            ClassWriter modClass = new ClassWriter(0);
            modClass.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "test/library/Example", null, "java/lang/Object", null);
            var mod = modClass.visitAnnotation("Lnet/minecraftforge/fml/common/Mod;", true);
            mod.visit("modid", "example");
            mod.visit("acceptedMinecraftVersions", "[1.12.2]");
            mod.visitEnd();
            modClass.visitEnd();
            out.putNextEntry(new ZipEntry("test/library/Example.class"));
            out.write(modClass.toByteArray());
            out.closeEntry();

            ClassWriter packageInfo = new ClassWriter(0);
            packageInfo.visit(Opcodes.V1_8, Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE, "test/publicapi/package-info", null,
                    "java/lang/Object", null);
            var declaredApi = packageInfo.visitAnnotation("Lnet/minecraftforge/fml/common/API;", true);
            declaredApi.visit("provides", "example.api");
            declaredApi.visit("apiVersion", "1.0");
            declaredApi.visit("owner", "example");
            declaredApi.visitEnd();
            packageInfo.visitEnd();
            out.putNextEntry(new ZipEntry("test/publicapi/package-info.class"));
            out.write(packageInfo.toByteArray());
            out.closeEntry();

            ClassWriter apiClass = new ClassWriter(0);
            apiClass.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "test/publicapi/Type", null, "java/lang/Object", null);
            apiClass.visitEnd();
            out.putNextEntry(new ZipEntry("test/publicapi/Type.class"));
            out.write(apiClass.toByteArray());
            out.closeEntry();
        }

        var jars = new ArrayList<LegacyJar>();
        var units = LegacyApiLibraries1122.discover(mods, dir.resolve("work"), Set.of("example"), jars);
        assertEquals(1, units.size());
        assertEquals("legacyconnector_relocated/sbs_1_12_2/test/publicapi/Type",
                SideBySide.of(units).mapClass(LegacyVersion.V1_12_2, "test/publicapi/Type"));
        try (var zip = new ZipFile(jars.getFirst().path.toFile())) {
            assertNotNull(zip.getEntry("test/publicapi/Type.class"),
                    "classes in Forge-declared API packages must accompany the mod's entrypoint package");
        }
    }

    @Test void loadTConstructApiBesideItsNativeReplacement(@TempDir Path dir) throws Exception {
        Path mods = dir.resolve("mods");
        Path api = Files.createDirectories(mods.resolve("1.12.2/api")).resolve("tconstruct-api.jar");
        try (var out = new ZipOutputStream(Files.newOutputStream(api))) {
            ClassWriter cls = new ClassWriter(0);
            cls.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "slimeknights/tconstruct/TConstruct", null,
                    "java/lang/Object", null);
            var mod = cls.visitAnnotation("Lnet/minecraftforge/fml/common/Mod;", true);
            mod.visit("modid", "tconstruct");
            mod.visit("acceptedMinecraftVersions", "[1.12.2]");
            mod.visitEnd();
            cls.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "pulseManager",
                    "Lslimeknights/mantle/pulsar/control/PulseManager;", null, null).visitEnd();
            var init = cls.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
            init.visitCode();
            init.visitFieldInsn(Opcodes.GETSTATIC, "slimeknights/tconstruct/TConstruct", "pulseManager",
                    "Lslimeknights/mantle/pulsar/control/PulseManager;");
            init.visitTypeInsn(Opcodes.NEW, "slimeknights/tconstruct/modules/tools/ToolPulse");
            init.visitInsn(Opcodes.DUP);
            init.visitMethodInsn(Opcodes.INVOKESPECIAL, "slimeknights/tconstruct/modules/tools/ToolPulse", "<init>", "()V", false);
            init.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "slimeknights/mantle/pulsar/control/PulseManager", "registerPulse",
                    "(Ljava/lang/Object;)V", false);
            init.visitMethodInsn(Opcodes.INVOKESTATIC, "slimeknights/tconstruct/library/book/TinkerBook", "init", "()V", false);
            init.visitInsn(Opcodes.RETURN);
            init.visitMaxs(3, 0);
            init.visitEnd();
            cls.visitEnd();
            out.putNextEntry(new ZipEntry("slimeknights/tconstruct/TConstruct.class"));
            out.write(cls.toByteArray());
            out.closeEntry();
        }

        Properties config = new Properties();
        config.setProperty("mods.alias.tconstruct", "modernfoundry");
        LibraryBridges.applyUserConfig(config);
        try {
            var jars = new ArrayList<LegacyJar>();
            var units = LegacyApiLibraries1122.discover(mods, dir.resolve("work"), Set.of("modernfoundry"), jars);
            assertEquals(1, units.size());
            assertEquals("tconstruct", units.getFirst().modId());
            assertEquals("legacyconnector_relocated/sbs_1_12_2/slimeknights/tconstruct/TConstruct",
                    SideBySide.of(units).mapClass(LegacyVersion.V1_12_2, "slimeknights/tconstruct/TConstruct"));

            try (var zip = new ZipFile(jars.getFirst().path.toFile())) {
                ClassNode node = new ClassNode();
                new ClassReader(zip.getInputStream(zip.getEntry("slimeknights/tconstruct/TConstruct.class"))).accept(node, 0);
                assertNull(node.visibleAnnotations, "the API copy must not announce a second FML mod");
                var clinit = node.methods.stream().filter(method -> method.name.equals("<clinit>")).findFirst().orElseThrow();
                for (var insn = clinit.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode call) {
                        assertFalse(call.owner.equals("slimeknights/mantle/pulsar/control/PulseManager")
                                        && call.name.equals("registerPulse"),
                                "the isolated API must not register legacy TConstruct content modules");
                        assertFalse(call.owner.equals("slimeknights/tconstruct/library/book/TinkerBook"),
                                "the isolated API must not initialize the legacy book/content system");
                    }
                }
            }
        } finally {
            LibraryBridges.applyUserConfig(new Properties());
        }
    }
}
