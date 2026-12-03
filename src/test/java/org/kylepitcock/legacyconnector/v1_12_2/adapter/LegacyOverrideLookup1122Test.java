package org.kylepitcock.legacyconnector.v1_12_2.adapter;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

class LegacyOverrideLookup1122Test implements Opcodes {
    private static final String BLOCK = "legacyconnector.v1_12_2.net.minecraft.block.Block";
    private static byte[] block(String name, String parent, boolean opaque) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(V1_8, ACC_PUBLIC | ACC_SUPER, name.replace('.', '/'), null, parent.replace('.', '/'), null);
        writer.visitMethod(ACC_PUBLIC | ACC_ABSTRACT, "clientSprite", "()Lfixture/MissingClientSprite;", null, null).visitEnd();
        if (opaque) {
            var m = writer.visitMethod(ACC_PUBLIC, "isOpaqueCube", "(Llegacyconnector/v1_12_2/net/minecraft/block/state/IBlockState;)Z", null, null);
            m.visitCode(); m.visitInsn(ICONST_1); m.visitInsn(IRETURN); m.visitMaxs(1, 2); m.visitEnd();
        }
        writer.visitEnd(); return writer.toByteArray();
    }
    private static final class Loader extends ClassLoader {
        final Map<String, byte[]> definitions = new HashMap<>(), resources = new HashMap<>();
        Loader() { super(LegacyOverrideLookup1122Test.class.getClassLoader()); }
        @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (name.equals("fixture.MissingClientSprite")) throw new IllegalStateException("client-only type loaded");
            return super.loadClass(name, resolve);
        }
        @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
            byte[] data = definitions.get(name); if (data == null) throw new ClassNotFoundException(name);
            return defineClass(name, data, 0, data.length);
        }
        @Override public InputStream getResourceAsStream(String resource) {
            if (resource.endsWith(".class")) {
                String name = resource.substring(0, resource.length() - 6).replace('/', '.');
                byte[] data = resources.getOrDefault(name, definitions.get(name));
                if (data != null) return new ByteArrayInputStream(data);
            }
            return super.getResourceAsStream(resource);
        }
    }
    @Test void resolvesTransformedRuntimeOverridesWithoutLoadingUnrelatedClientTypes() throws Exception {
        Loader loader = new Loader();
        loader.definitions.put("fixture.TransformedBlock", block("fixture.TransformedBlock", BLOCK, true));
        loader.resources.put("fixture.TransformedBlock", block("fixture.TransformedBlock", BLOCK, false));
        loader.definitions.put("fixture.PlainBlock", block("fixture.PlainBlock", BLOCK, false));
        Class<?> transformed = loader.loadClass("fixture.TransformedBlock"), plain = loader.loadClass("fixture.PlainBlock");
        assertThrows(IllegalStateException.class, () -> transformed.getDeclaredMethod("isOpaqueCube", IBlockState.class));
        assertTrue(LegacyOverrideLookup1122.overrides(transformed, "isOpaqueCube", IBlockState.class));
        assertFalse(LegacyOverrideLookup1122.overrides(plain, "isOpaqueCube", IBlockState.class));
        assertTrue(LegacyOverrideLookup1122.overrides(plain, "unavailableSignature", IBlockState.class));
    }
    @Test void keepsOverridesInheritedThroughSynthesizedPassThrough() throws Exception {
        Loader loader = new Loader();
        loader.definitions.put("fixture.Parent", block("fixture.Parent", BLOCK, true));
        loader.definitions.put("legacyconnector_synth.fixture.PassThrough", block("legacyconnector_synth.fixture.PassThrough", "fixture.Parent", true));
        loader.definitions.put("fixture.Child", block("fixture.Child", "legacyconnector_synth.fixture.PassThrough", false));
        assertTrue(LegacyOverrideLookup1122.overrides(loader.loadClass("fixture.Child"), "isOpaqueCube", IBlockState.class));
        loader.definitions.put("legacyconnector_synth.fixture.OnlyPassThrough", block("legacyconnector_synth.fixture.OnlyPassThrough", BLOCK, true));
        loader.definitions.put("fixture.PlainChild", block("fixture.PlainChild", "legacyconnector_synth.fixture.OnlyPassThrough", false));
        assertFalse(LegacyOverrideLookup1122.overrides(loader.loadClass("fixture.PlainChild"), "isOpaqueCube", IBlockState.class));
    }
}
