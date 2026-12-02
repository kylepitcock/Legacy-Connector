package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

/** A Forge 1.20.1 build shipping a {@code neoforge.mods.toml} that claims 1.21.1 (#396) is ours, not a native mod. */
class MislabelledForgeJarTest {

    @Test
    void srgForgeJarWithNeoForgeTomlIsTaken(@TempDir Path dir) throws Exception {
        assertNotNull(LegacyJarInspector.inspect(jar(dir, "a.jar", "m_123341_")));
    }

    @Test
    void jarWithCodeForBothLoadersIsLeftToTheGame(@TempDir Path dir) throws Exception {
        assertNull(LegacyJarInspector.inspect(jar(dir, "b.jar", "m_123341_", "net/neoforged/fml/common/Mod")));
    }

    @Test
    void mojangNamedJarIsLeftToTheGame(@TempDir Path dir) throws Exception {
        assertNull(LegacyJarInspector.inspect(jar(dir, "c.jar", "getX")));
    }

    private static Path jar(Path dir, String name, String method, String... otherMods) throws Exception {
        Path path = dir.resolve(name);
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "example/Example", null, "java/lang/Object", null);
        cw.visitAnnotation("Lnet/minecraftforge/fml/common/Mod;", true).visitEnd();
        for (String other : otherMods) cw.visitAnnotation("L" + other + ";", true).visitEnd();
        var mv = cw.visitMethod(Opcodes.ACC_STATIC, "x", "(Lnet/minecraft/core/BlockPos;)V", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "net/minecraft/core/BlockPos", method, "()I", false);
        mv.visitInsn(Opcodes.POP);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(path))) {
            entry(out, "META-INF/mods.toml", toml("forge", "[47,)", "[1.20.1,1.21)").getBytes(StandardCharsets.UTF_8));
            entry(out, "META-INF/neoforge.mods.toml", toml("neoforge", "[21,)", "[1.21,1.22)").getBytes(StandardCharsets.UTF_8));
            entry(out, "example/Example.class", cw.toByteArray());
        }
        return path;
    }

    private static String toml(String loader, String loaderRange, String minecraft) {
        return """
                modLoader="javafml"
                loaderVersion="[1,)"
                license="MIT"
                [[mods]]
                modId="example"
                version="1.0"
                [[dependencies.example]]
                modId="%s"
                versionRange="%s"
                [[dependencies.example]]
                modId="minecraft"
                versionRange="%s"
                """.formatted(loader, loaderRange, minecraft);
    }

    private static void entry(ZipOutputStream out, String name, byte[] bytes) throws Exception {
        out.putNextEntry(new ZipEntry(name));
        out.write(bytes);
        out.closeEntry();
    }
}
