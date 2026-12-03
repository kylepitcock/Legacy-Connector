package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

class ItemCapabilities1122Test implements Opcodes {
    private static final String BASE = "legacyconnector/v1_12_2/net/minecraft/item/Item";
    private static final String STACK = "legacyconnector.v1_12_2.net.minecraft.item.ItemStack";
    private static final String NBT = "legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound";
    private static final String PROVIDER = "legacyconnector/v1_12_2/net/minecraftforge/common/capabilities/ICapabilityProvider";
    private static byte[] item(String name, String parent, boolean capability) { return item(name, parent, capability, true); }
    private static byte[] item(String name, String parent, boolean capability, boolean isPublic) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(V1_8, (isPublic ? ACC_PUBLIC : 0) | ACC_SUPER, name.replace('.', '/'), null, parent.replace('.', '/'), null);
        // Reflection tries to resolve this unrelated client-only return type, even though its method is not requested.
        writer.visitMethod(ACC_PUBLIC | ACC_ABSTRACT, "clientSprite", "()Lfixture/MissingClientSprite;", null, null).visitEnd();
        if (capability) {
            var method = writer.visitMethod(ACC_PUBLIC, "initCapabilities", "(L" + STACK.replace('.', '/') + ";L" + NBT.replace('.', '/') + ";)L" + PROVIDER + ";", null, null);
            method.visitCode(); method.visitInsn(ACONST_NULL); method.visitInsn(ARETURN); method.visitMaxs(1, 3); method.visitEnd();
        }
        writer.visitEnd();
        return writer.toByteArray();
    }
    private static class Loader extends ClassLoader {
        final Map<String, byte[]> definitions = new HashMap<>();
        boolean hideResources;
        final Map<String, byte[]> resources = new HashMap<>();
        Loader() { super(ItemCapabilities1122Test.class.getClassLoader()); }
        @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (name.equals("fixture.MissingClientSprite")) throw new IllegalStateException("client-only type loaded");
            return super.loadClass(name, resolve);
        }
        @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
            byte[] data = definitions.get(name); if (data == null) throw new ClassNotFoundException(name);
            return defineClass(name, data, 0, data.length);
        }
        @Override public InputStream getResourceAsStream(String resource) {
            if (!hideResources && resource.startsWith("fixture/") && resource.endsWith(".class")) {
                String name = resource.substring(0, resource.length() - 6).replace('/', '.');
                byte[] data = resources.getOrDefault(name, definitions.get(name));
                if (data != null) return new ByteArrayInputStream(data);
            }
            return super.getResourceAsStream(resource);
        }
    }
    @Test void inspectsOwnAndInheritedCapabilitiesWithoutResolvingClientOnlySignatures() throws Exception {
        Loader loader = new Loader();
        loader.definitions.put("fixture.Capable", item("fixture.Capable", BASE, true));
        loader.definitions.put("fixture.Child", item("fixture.Child", "fixture.Capable", false));
        loader.definitions.put("fixture.Plain", item("fixture.Plain", BASE, false));
        Class<?> capable = loader.loadClass("fixture.Capable"), child = loader.loadClass("fixture.Child"), plain = loader.loadClass("fixture.Plain");
        assertThrows(IllegalStateException.class, () -> capable.getMethod("initCapabilities", Class.forName(STACK), Class.forName(NBT)));
        var method = java.lang.invoke.MethodHandles.publicLookup().findVirtual(capable, "initCapabilities", java.lang.invoke.MethodType.methodType(
                legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.ICapabilityProvider.class,
                legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class,
                legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound.class));
        assertEquals(capable, java.lang.invoke.MethodHandles.publicLookup().revealDirect(method).getDeclaringClass());
        assertTrue(ItemCapabilities1122.declaresCapabilities(capable));
        assertTrue(ItemCapabilities1122.declaresCapabilities(child));
        assertFalse(ItemCapabilities1122.declaresCapabilities(plain));
    }
    @Test void usesRuntimeClassRatherThanUntransformedResource() throws Exception {
        Loader loader = new Loader();
        loader.definitions.put("fixture.Transformed", item("fixture.Transformed", BASE, true));
        loader.resources.put("fixture.Transformed", item("fixture.Transformed", BASE, false));
        Class<?> type = loader.loadClass("fixture.Transformed");
        assertTrue(ItemCapabilities1122.declaresCapabilities(type));
    }
    @Test void treatsInaccessibleClassesConservatively() throws Exception {
        Loader loader = new Loader(); loader.definitions.put("fixture.Inaccessible", item("fixture.Inaccessible", BASE, false, false));
        assertTrue(ItemCapabilities1122.declaresCapabilities(loader.loadClass("fixture.Inaccessible")));
    }
}
