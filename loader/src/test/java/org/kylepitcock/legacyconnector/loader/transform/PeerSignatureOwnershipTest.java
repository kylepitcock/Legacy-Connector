package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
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
import org.objectweb.asm.tree.MethodInsnNode;

/** A peer's methods must be indexed with the same API types as its translated bytes. */
class PeerSignatureOwnershipTest {
    @TempDir Path temp;
    private static final String API = "example/api/Value";
    private static final String SHIM = "legacyconnector/v1_12_2/" + API;
    private static final String HELPER = "example/helper/Helper";
    private static final String CALLER = "example/addon/Caller";

    private static byte[] api() {
        var w = new ClassWriter(0);
        w.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE,
                API, null, "java/lang/Object", null);
        w.visitEnd();
        return w.toByteArray();
    }

    private static byte[] helper() {
        var w = new ClassWriter(0);
        w.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, HELPER, null, "java/lang/Object", null);
        var m = w.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "value", "()L" + API + ";", null, null);
        m.visitCode(); m.visitInsn(Opcodes.ACONST_NULL); m.visitInsn(Opcodes.ARETURN); m.visitMaxs(1, 0); m.visitEnd();
        w.visitEnd(); return w.toByteArray();
    }

    private static byte[] caller() {
        var w = new ClassWriter(0);
        w.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, CALLER, null, "java/lang/Object", null);
        var m = w.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "read", "()L" + API + ";", null, null);
        m.visitCode(); m.visitMethodInsn(Opcodes.INVOKESTATIC, HELPER, "value", "()L" + API + ";", false);
        m.visitInsn(Opcodes.ARETURN); m.visitMaxs(1, 0); m.visitEnd(); w.visitEnd(); return w.toByteArray();
    }

    private LegacyJar jar(String filename, String name, byte[] bytes) throws Exception {
        var path = temp.resolve(filename);
        try (var out = new JarOutputStream(Files.newOutputStream(path))) {
            out.putNextEntry(new JarEntry(name + ".class")); out.write(bytes); out.closeEntry();
        }
        var jar = new LegacyJar(path); jar.version = LegacyVersion.V1_12_2; return jar;
    }

    private void check(boolean bridged) throws Exception {
        LegacyVersion.setBridgedRoots(bridged ? List.of(API) : List.of());
        try {
            var shim = new ClassInfo(SHIM, "java/lang/Object", List.of(), Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT);
            var transformer = new LegacyJarTransformer(new ShimIndex(Map.of(SHIM, shim)), getClass().getClassLoader());
            var api = jar("api.jar", API, api()); var helper = jar("helper.jar", HELPER, helper());
            var caller = jar("caller.jar", CALLER, caller());
            var names = new HashSet<String>();
            for (var jar : List.of(api, helper, caller)) names.addAll(transformer.originalClassNames(jar));
            var peers = new PeerClasses();
            for (var jar : List.of(api, helper, caller)) peers.add(transformer.scan(jar, names));
            String resultType = bridged ? SHIM : API;
            assertTrue(peers.classes().get(HELPER).hasMethod("value", "()L" + resultType + ";"));
            var out = temp.resolve("output.jar");
            transformer.transform(caller, out, peers.classes());
            try (var zip = new ZipFile(out.toFile())) {
                var node = new ClassNode();
                new ClassReader(zip.getInputStream(zip.getEntry(CALLER + ".class"))).accept(node, 0);
                var call = (MethodInsnNode) node.methods.get(0).instructions.getFirst();
                assertEquals(HELPER, call.owner);
                assertEquals("()L" + resultType + ";", call.desc);
            }
        } finally { LegacyVersion.setBridgedRoots(List.of()); }
    }

    @Test void realPeerTypeIsUsedForProviderSignature() throws Exception { check(false); }
    @Test void activeBridgeStillWinsForProviderSignature() throws Exception { check(true); }
}
