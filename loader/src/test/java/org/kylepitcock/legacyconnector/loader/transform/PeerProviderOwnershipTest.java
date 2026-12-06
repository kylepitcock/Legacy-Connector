package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.kylepitcock.legacyconnector.loader.shim.ClassInfo;
import org.kylepitcock.legacyconnector.loader.shim.ShimIndex;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;

class PeerProviderOwnershipTest {
    @TempDir Path temp;
    private static final String PROVIDER = "example/provider/Items";
    private static final String SHIM = "legacyconnector/v1_12_2/" + PROVIDER;
    private static final String CONSUMER = "example/addon/Use";

    private static byte[] provider() {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, PROVIDER, null, "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "value", "I", null, null).visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] consumer() {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, CONSUMER, null, "java/lang/Object", null);
        var method = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "read", "()I", null, null);
        method.visitCode();
        method.visitFieldInsn(Opcodes.GETSTATIC, PROVIDER, "value", "I");
        method.visitInsn(Opcodes.IRETURN);
        method.visitMaxs(1, 0);
        method.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private LegacyJar jar(String filename, String name, byte[] bytes) throws Exception {
        Path path = temp.resolve(filename);
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(path))) {
            out.putNextEntry(new JarEntry(name + ".class"));
            out.write(bytes);
            out.closeEntry();
        }
        LegacyJar jar = new LegacyJar(path);
        jar.version = LegacyVersion.V1_12_2;
        return jar;
    }

    @Test
    void providerInAnotherLegacyJarWinsOverAnOptionalShim() throws Exception {
        ClassInfo shimClass = new ClassInfo(SHIM, "java/lang/Object", List.of(), Opcodes.ACC_PUBLIC);
        ShimIndex index = new ShimIndex(Map.of(SHIM, shimClass));
        LegacyJarTransformer transformer = new LegacyJarTransformer(index, getClass().getClassLoader());
        LegacyJar provider = jar("provider.jar", PROVIDER, provider());
        LegacyJar consumer = jar("consumer.jar", CONSUMER, consumer());
        PeerClasses peers = new PeerClasses();
        peers.add(transformer.scan(provider));
        assertTrue(peers.classes().containsKey(PROVIDER), "scan must index the class at its actual translated name");
        assertFalse(peers.classes().containsKey(SHIM));

        Path output = temp.resolve("translated.jar");
        transformer.transform(consumer, output, peers.classes());
        try (ZipFile zip = new ZipFile(output.toFile())) {
            ClassNode transformed = new ClassNode();
            new ClassReader(zip.getInputStream(zip.getEntry(CONSUMER + ".class"))).accept(transformed, 0);
            var field = (FieldInsnNode) transformed.methods.get(0).instructions.getFirst();
            assertEquals(PROVIDER, field.owner);
            assertEquals("value", field.name);
        }
    }

    @Test
    void activeBridgeStillWinsOverReplacedProvider() throws Exception {
        LegacyVersion.setBridgedRoots(List.of("example/provider/"));
        try {
            ClassInfo shimClass = new ClassInfo(SHIM, "java/lang/Object", List.of(), Opcodes.ACC_PUBLIC);
            shimClass.fields.put("value:I", Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC);
            ShimIndex index = new ShimIndex(Map.of(SHIM, shimClass));
            LegacyJarTransformer transformer = new LegacyJarTransformer(index, getClass().getClassLoader());
            LegacyJar provider = jar("provider-active.jar", PROVIDER, provider());
            LegacyJar consumer = jar("consumer-active.jar", CONSUMER, consumer());
            PeerClasses peers = new PeerClasses();
            peers.add(transformer.scan(provider));
            assertFalse(peers.classes().containsKey(PROVIDER), "replaced API definitions must not become peer providers");
            Path output = temp.resolve("active-translated.jar");
            transformer.transform(consumer, output, peers.classes());
            try (ZipFile zip = new ZipFile(output.toFile())) {
                ClassNode transformed = new ClassNode();
                new ClassReader(zip.getInputStream(zip.getEntry(CONSUMER + ".class"))).accept(transformed, 0);
                var field = (FieldInsnNode) transformed.methods.get(0).instructions.getFirst();
                assertEquals(SHIM, field.owner);
            }
        } finally {
            LegacyVersion.setBridgedRoots(List.of());
        }
    }
}
