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
    private static final String BREAK_ARGS = "(Llegacyconnector/v1_12_2/net/minecraft/world/World;Llegacyconnector/v1_12_2/net/minecraft/util/math/BlockPos;Llegacyconnector/v1_12_2/net/minecraft/block/state/IBlockState;)";
    private static byte[] breakBlock(String name, boolean actualOverride, boolean clientReturn) {
        return breakBlock(name, actualOverride, clientReturn, false);
    }
    private static byte[] breakBlock(String name, boolean actualOverride, boolean clientReturn, boolean harvestOverride) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(V1_8, ACC_PUBLIC | ACC_SUPER, name.replace('.', '/'), null, BLOCK.replace('.', '/'), null);
        if (actualOverride) {
            var m = writer.visitMethod(ACC_PUBLIC, "breakBlock", BREAK_ARGS + "V", null, null);
            m.visitCode(); m.visitInsn(RETURN); m.visitMaxs(0, 4); m.visitEnd();
        }
        if (harvestOverride) {
            String args = "(Llegacyconnector/v1_12_2/net/minecraft/world/World;Llegacyconnector/v1_12_2/net/minecraft/entity/player/EntityPlayer;Llegacyconnector/v1_12_2/net/minecraft/util/math/BlockPos;Llegacyconnector/v1_12_2/net/minecraft/block/state/IBlockState;Llegacyconnector/v1_12_2/net/minecraft/tileentity/TileEntity;Llegacyconnector/v1_12_2/net/minecraft/item/ItemStack;)V";
            var m = writer.visitMethod(ACC_PUBLIC, "harvestBlock", args, null, null);
            m.visitCode(); m.visitInsn(RETURN); m.visitMaxs(0, 7); m.visitEnd();
        }
        if (clientReturn) {
            var m = writer.visitMethod(ACC_PUBLIC, "breakBlock", BREAK_ARGS + "Lfixture/MissingClientSprite;", null, null);
            m.visitCode(); m.visitInsn(ACONST_NULL); m.visitInsn(ARETURN); m.visitMaxs(1, 4); m.visitEnd();
        }
        writer.visitEnd(); return writer.toByteArray();
    }
    private static byte[] removal(String name, boolean actualOverride) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(V1_8, ACC_PUBLIC | ACC_SUPER, name.replace('.', '/'), null, BLOCK.replace('.', '/'), null);
        if (actualOverride) {
            String descriptor = "(Llegacyconnector/v1_12_2/net/minecraft/block/state/IBlockState;Llegacyconnector/v1_12_2/net/minecraft/world/World;Llegacyconnector/v1_12_2/net/minecraft/util/math/BlockPos;Llegacyconnector/v1_12_2/net/minecraft/entity/player/EntityPlayer;Z)Z";
            var method = writer.visitMethod(ACC_PUBLIC, "removedByPlayer", descriptor, null, null);
            method.visitCode(); method.visitInsn(ICONST_1); method.visitInsn(IRETURN); method.visitMaxs(1, 6); method.visitEnd();
        }
        writer.visitEnd(); return writer.toByteArray();
    }
    private static final class Loader extends ClassLoader {
        final Map<String, byte[]> definitions = new HashMap<>(), resources = new HashMap<>();
        final java.util.Set<String> unreadable = new java.util.HashSet<>();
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
                if (unreadable.contains(name)) return null;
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
        assertFalse(LegacyOverrideLookup1122.overrides(plain, "unavailableSignature", IBlockState.class));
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

    @Test void missingResourceDoesNotInventDestructiveCallbacks() throws Exception {
        Loader loader = new Loader();
        loader.definitions.put("fixture.Unreadable", breakBlock("fixture.Unreadable", false, false));
        loader.unreadable.add("fixture.Unreadable");
        Class<?> plain = loader.loadClass("fixture.Unreadable");
        assertFalse(LegacyOverrideLookup1122.overrides(plain, "breakBlock",
                legacyconnector.v1_12_2.net.minecraft.world.World.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class, IBlockState.class));
        assertFalse(LegacyOverrideLookup1122.overrides(plain, "harvestBlock",
                legacyconnector.v1_12_2.net.minecraft.world.World.class,
                legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class, IBlockState.class,
                legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntity.class,
                legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class));
    }
    @Test void triesBaseDescriptorAfterUnresolvableClientReturnAndDetectsRuntimeBridge() throws Exception {
        Loader loader = new Loader();
        loader.definitions.put("fixture.OtherReturn", breakBlock("fixture.OtherReturn", false, true));
        loader.definitions.put("fixture.RuntimeBridge", breakBlock("fixture.RuntimeBridge", true, true));
        loader.resources.put("fixture.RuntimeBridge", breakBlock("fixture.RuntimeBridge", false, true));
        Class<?>[] params = {legacyconnector.v1_12_2.net.minecraft.world.World.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class, IBlockState.class};
        assertFalse(LegacyOverrideLookup1122.overrides(loader.loadClass("fixture.OtherReturn"), "breakBlock", params));
        assertTrue(LegacyOverrideLookup1122.overrides(loader.loadClass("fixture.RuntimeBridge"), "breakBlock", params));
        loader.definitions.put("fixture.HarvestBridge", breakBlock("fixture.HarvestBridge", false, false, true));
        loader.resources.put("fixture.HarvestBridge", breakBlock("fixture.HarvestBridge", false, false));
        assertTrue(LegacyOverrideLookup1122.overrides(loader.loadClass("fixture.HarvestBridge"), "harvestBlock",
                legacyconnector.v1_12_2.net.minecraft.world.World.class,
                legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class, IBlockState.class,
                legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntity.class,
                legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class));
    }

    @Test void lookupUnavailableKeepsModernRemovalAndOtherDefaultPaths() throws Exception {
        Loader loader = new Loader(); loader.definitions.put("fixture.LookupUnavailable", breakBlock("fixture.LookupUnavailable", true, false, true));
        Class<?> type = loader.loadClass("fixture.LookupUnavailable");
        assertFalse(LegacyOverrideLookup1122.overridesWithLookup(type, null, "removedByPlayer", IBlockState.class,
                legacyconnector.v1_12_2.net.minecraft.world.World.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class,
                legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer.class, boolean.class));
        assertFalse(LegacyOverrideLookup1122.overridesWithLookup(type, null, "breakBlock",
                legacyconnector.v1_12_2.net.minecraft.world.World.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class, IBlockState.class));
        assertFalse(LegacyOverrideLookup1122.overridesWithLookup(type, null, "harvestBlock",
                legacyconnector.v1_12_2.net.minecraft.world.World.class,
                legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class, IBlockState.class,
                legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntity.class,
                legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class));
        assertFalse(LegacyOverrideLookup1122.overridesWithLookup(type, null, "isOpaqueCube", IBlockState.class));
        loader.definitions.put("fixture.RemovalBridge", removal("fixture.RemovalBridge", true));
        loader.resources.put("fixture.RemovalBridge", removal("fixture.RemovalBridge", false));
        assertTrue(LegacyOverrideLookup1122.overrides(loader.loadClass("fixture.RemovalBridge"), "removedByPlayer", IBlockState.class,
                legacyconnector.v1_12_2.net.minecraft.world.World.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class,
                legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer.class, boolean.class));
        assertTrue(LegacyOverrideLookup1122.overrides(type, "breakBlock",
                legacyconnector.v1_12_2.net.minecraft.world.World.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class, IBlockState.class));
    }
    private static byte[] item(String name, boolean translatedOverride) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(V1_8, ACC_PUBLIC | ACC_SUPER, name.replace('.', '/'), null,
                "legacyconnector/v1_12_2/net/minecraft/item/Item", null);
        writer.visitMethod(ACC_PUBLIC | ACC_ABSTRACT, "clientSprite", "()Lfixture/MissingClientSprite;", null, null).visitEnd();
        if (translatedOverride) {
            var method = writer.visitMethod(ACC_PUBLIC, "getTranslationKey",
                    "(Llegacyconnector/v1_12_2/net/minecraft/item/ItemStack;)Ljava/lang/String;", null, null);
            method.visitCode(); method.visitLdcInsn("fixture"); method.visitInsn(ARETURN); method.visitMaxs(1, 2); method.visitEnd();
        }
        writer.visitEnd(); return writer.toByteArray();
    }

    @Test void hostsScanActualItemWithoutResolvingUnrelatedClientSignatures() throws Exception {
        Loader loader = new Loader();
        loader.definitions.put("fixture.HostItem", item("fixture.HostItem", true));
        loader.resources.put("fixture.HostItem", item("fixture.HostItem", false));
        loader.definitions.put("fixture.PlainHostItem", item("fixture.PlainHostItem", false));
        Class<?> actual = loader.loadClass("fixture.HostItem");
        Class<?> plain = loader.loadClass("fixture.PlainHostItem");
        Class<?> argument = legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class;
        assertThrows(IllegalStateException.class, () -> actual.getDeclaredMethod("getTranslationKey", argument));
        assertTrue(org.kylepitcock.legacyconnector.v1_12_2.entity.Hosts1122.overrides(actual, "getTranslationKey", argument));
        assertFalse(org.kylepitcock.legacyconnector.v1_12_2.entity.Hosts1122.overrides(plain, "getTranslationKey", argument));
    }

    @Test void hostsScanStopsAtTheFirstConnectorClass() throws Exception {
        Loader loader = new Loader();
        loader.definitions.put("fixture.EntityParent", block("fixture.EntityParent", BLOCK, true));
        loader.definitions.put("legacyconnector_synth.fixture.Boundary", block("legacyconnector_synth.fixture.Boundary", "fixture.EntityParent", false));
        loader.definitions.put("fixture.EntityChild", block("fixture.EntityChild", "legacyconnector_synth.fixture.Boundary", false));
        assertFalse(org.kylepitcock.legacyconnector.v1_12_2.entity.Hosts1122.overrides(
                loader.loadClass("fixture.EntityChild"), "isOpaqueCube", IBlockState.class));
    }

}
