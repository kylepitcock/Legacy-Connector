package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

class Forge1122ScanOverlayTest {
    private static byte[] emptyClass(String name) {
        var w = new ClassWriter(0);
        w.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, name, null, "java/lang/Object", null);
        w.visitEnd();
        return w.toByteArray();
    }

    private static ClassNode read(byte[] b) {
        var n = new ClassNode();
        new ClassReader(b).accept(n, 0);
        return n;
    }

    @Test void exposesForgeMethodsOnlyFor1122AndDoesNotDuplicate() {
        for (String name : new String[]{"net/minecraft/block/Block", "net/minecraft/block/BlockFire"}) {
            byte[] original = emptyClass(name);
            assertSame(original, Forge1122ScanOverlay.apply("1.7.10", name, original));
            byte[] expanded = Forge1122ScanOverlay.apply("1.12.2", name, original);
            assertEquals(1, read(expanded).methods.size());
            assertSame(expanded, Forge1122ScanOverlay.apply("1.12.2", name, expanded));
        }
    }

    @Test void detectsARealShapeOfForgeReturnEdits() {
        String block = "net/minecraft/block/Block";
        byte[] source = Forge1122ScanOverlay.apply("1.12.2", block, emptyClass(block));
        var before = read(source);
        var after = read(source);
        var m = after.methods.getFirst();
        var extra = new InsnList();
        extra.add(new VarInsnNode(Opcodes.ALOAD, 1));
        extra.add(new VarInsnNode(Opcodes.ALOAD, 2));
        extra.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "example/Hooks", "resistance", "(FLnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)F", false));
        m.instructions.insertBefore(m.instructions.getLast(), extra);
        var hooks = CoremodHookDiscovery.hooks(before, after);
        assertEquals(1, hooks.size());
        assertTrue(hooks.getFirst().site().endsWith(")F#tail"));

        String fire = "net/minecraft/block/BlockFire";
        source = Forge1122ScanOverlay.apply("1.12.2", fire, emptyClass(fire));
        before = read(source);
        after = read(source);
        m = after.methods.getFirst();
        extra = new InsnList();
        extra.add(new VarInsnNode(Opcodes.ALOAD, 1));
        extra.add(new VarInsnNode(Opcodes.ALOAD, 2));
        extra.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "example/Hooks", "fire", "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z", false));
        extra.add(new InsnNode(Opcodes.IAND));
        m.instructions.insertBefore(m.instructions.getLast(), extra);
        hooks = CoremodHookDiscovery.hooks(before, after);
        assertEquals(1, hooks.size());
        assertEquals("iand", hooks.getFirst().combineOp());
        assertTrue(hooks.getFirst().site().contains("#after:invokevirtual net/minecraft/block/Block.isFlammable"));
    }

    @Test void recordsDuplicateBeforeCombiningAConsumedValue() {
        var h = new CoremodHookDiscovery.Hook("site", "example/Hooks", "change", "(I)I",
                java.util.List.of("dup", "invokestatic example/Hooks.change(I)I", "iand"), java.util.List.of());
        assertEquals("iand_dup", h.combineOp());
        var other = new CoremodHookDiscovery.Hook("site", "example/Hooks", "change", "(I)I",
                java.util.List.of("invokestatic example/Hooks.change(I)I", "iand"), java.util.List.of());
        assertEquals("iand", other.combineOp());
        var complex = new CoremodHookDiscovery.Hook("site", "example/Hooks", "change", "(I)I",
                java.util.List.of("dup", "iconst_1", "iadd", "invokestatic example/Hooks.change(I)I", "iand"), java.util.List.of());
        assertEquals("iand", complex.combineOp());
    }

    @Test void patchesVanillaFireExpressionsAndCopiesBurnBody() {
        String fire = "net/minecraft/block/BlockFire", block = "net/minecraft/block/Block";
        String worldPos = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)I";
        String oldBurn = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;ILjava/util/Random;I)V";
        String rate = "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)I";
        var node = new ClassNode();
        node.version = Opcodes.V1_8; node.access = Opcodes.ACC_PUBLIC; node.name = fire; node.superName = "java/lang/Object";
        var spread = new org.objectweb.asm.tree.MethodNode(Opcodes.ACC_PRIVATE, "func_176538_m", worldPos, null, null);
        spread.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        spread.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        spread.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
        spread.instructions.add(new VarInsnNode(Opcodes.ALOAD, 7));
        spread.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/util/math/BlockPos", "func_177972_a", "(Lnet/minecraft/util/EnumFacing;)Lnet/minecraft/util/math/BlockPos;", false));
        spread.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/world/World", "func_180495_p", "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;", false));
        spread.instructions.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "net/minecraft/block/state/IBlockState", "func_177230_c", "()Lnet/minecraft/block/Block;", true));
        spread.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, fire, "func_176534_d", "(Lnet/minecraft/block/Block;)I", false));
        spread.instructions.add(new InsnNode(Opcodes.IRETURN));
        node.methods.add(spread);
        var burn = new org.objectweb.asm.tree.MethodNode(Opcodes.ACC_PRIVATE, "func_176536_a", oldBurn, null, null);
        burn.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        burn.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        burn.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
        burn.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/world/World", "func_180495_p", "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;", false));
        burn.instructions.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "net/minecraft/block/state/IBlockState", "func_177230_c", "()Lnet/minecraft/block/Block;", true));
        burn.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, fire, "func_176532_c", "(Lnet/minecraft/block/Block;)I", false));
        burn.instructions.add(new VarInsnNode(Opcodes.ISTORE, 6));
        burn.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(burn);
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS); node.accept(writer);
        var patched = read(Forge1122ScanOverlay.apply("1.12.2", fire, writer.toByteArray()));
        var newSpread = patched.methods.stream().filter(m -> m.name.equals("func_176538_m")).findFirst().orElseThrow();
        var newBurn = patched.methods.stream().filter(m -> m.name.equals("tryCatchFire")).findFirst().orElseThrow();
        assertTrue(CoremodHookDiscovery.text(newSpread).contains("invokevirtual " + block + ".getFireSpreadSpeed" + rate));
        assertTrue(CoremodHookDiscovery.text(newBurn).contains("invokevirtual " + block + ".getFlammability" + rate));
        assertTrue(CoremodHookDiscovery.text(newBurn).contains("istore 7"));
        assertTrue(CoremodHookDiscovery.text(patched.methods.stream().filter(m -> m.name.equals("func_176536_a")).findFirst().orElseThrow())
                .contains("invokespecial " + fire + ".func_176532_c(Lnet/minecraft/block/Block;)I"));
    }
}
