package org.kylepitcock.legacyconnector.loader.transform;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Forge-added methods absent from the vanilla 1.12 client jar, supplied to post-deobfuscation hook discovery only. */
final class Forge1122ScanOverlay {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Legacy Connector");
    private static final String BLOCK = "net/minecraft/block/Block";
    private static final String FIRE = "net/minecraft/block/BlockFire";
    private static final String RESISTANCE = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/Entity;Lnet/minecraft/world/Explosion;)F";
    private static final String FLAMMABLE = "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)Z";
    private static final String FIRE_RATE = "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)I";
    private static final String NEIGHBOR = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)I";
    private static final String OLD_BURN = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;ILjava/util/Random;I)V";
    private static final String BURN = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;ILjava/util/Random;ILnet/minecraft/util/EnumFacing;)V";

    private Forge1122ScanOverlay() {}

    static byte[] apply(String version, String name, byte[] bytes) {
        if (!"1.12.2".equals(version) || !(BLOCK.equals(name) || FIRE.equals(name))) return bytes;
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.EXPAND_FRAMES);
        if (!name.equals(node.name)) return bytes;
        boolean changed = false;
        if (BLOCK.equals(name) && missing(node, "getExplosionResistance", RESISTANCE)) {
            var m = new MethodNode(Opcodes.ACC_PUBLIC, "getExplosionResistance", RESISTANCE, null, null);
            m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
            m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 3));
            m.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BLOCK, "func_149638_a", "(Lnet/minecraft/entity/Entity;)F", false));
            m.instructions.add(new InsnNode(Opcodes.FRETURN));
            node.methods.add(m);
            changed = true;
        } else if (FIRE.equals(name)) {
            if (missing(node, "canCatchFire", FLAMMABLE)) {
                var m = new MethodNode(Opcodes.ACC_PUBLIC, "canCatchFire", FLAMMABLE, null, null);
                m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
                m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
                m.instructions.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "net/minecraft/world/IBlockAccess", "func_180495_p", "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;", true));
                m.instructions.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "net/minecraft/block/state/IBlockState", "func_177230_c", "()Lnet/minecraft/block/Block;", true));
                m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
                m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
                m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 3));
                m.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BLOCK, "isFlammable", FLAMMABLE, false));
                m.instructions.add(new InsnNode(Opcodes.IRETURN));
                node.methods.add(m);
                changed = true;
            }
            boolean neighbor = patchNeighbor(node);
            boolean burn = addBurnMethod(node);
            changed |= neighbor || burn;
            if (!neighbor && hasMethod(node, "func_176538_m", NEIGHBOR)
                    && !containsCall(node, "func_176538_m", "getFireSpreadSpeed")) {
                LOG.warn("Legacy Connector: could not reconstruct Forge's 1.12 fire-spread scan site; affected coremod hooks may be unavailable");
            }
            if (!burn && hasMethod(node, "func_176536_a", OLD_BURN) && missing(node, "tryCatchFire", BURN)) {
                LOG.warn("Legacy Connector: could not reconstruct Forge's 1.12 fire-burn scan site; affected coremod hooks may be unavailable");
            }
        }
        if (!changed) return bytes;
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean missing(ClassNode node, String name, String descriptor) {
        return node.methods.stream().noneMatch(m -> m.name.equals(name) && m.desc.equals(descriptor));
    }

    private static boolean hasMethod(ClassNode node, String name, String descriptor) {
        return !missing(node, name, descriptor);
    }

    private static boolean containsCall(ClassNode node, String method, String target) {
        return node.methods.stream().filter(m -> m.name.equals(method)).flatMap(m -> java.util.Arrays.stream(m.instructions.toArray()))
                .anyMatch(i -> i instanceof MethodInsnNode call && call.owner.equals(BLOCK) && call.name.equals(target));
    }

    /** Replace the one vanilla encouragement expression with Forge's side-sensitive expression. */
    private static boolean patchNeighbor(ClassNode node) {
        for (var m : node.methods) if (m.name.equals("func_176538_m") && m.desc.equals(NEIGHBOR)) {
            for (var i : m.instructions.toArray()) if (i instanceof MethodInsnNode call && call.owner.equals(FIRE)
                    && call.name.equals("func_176534_d") && call.desc.equals("(Lnet/minecraft/block/Block;)I")) {
                AbstractInsnNode start = call;
                for (int n = 0; n < 7 && start != null; n++) start = previous(start);
                if (!(start instanceof VarInsnNode v) || v.getOpcode() != Opcodes.ALOAD || v.var != 0) return false;
                m.instructions.remove(start);
                var extra = new org.objectweb.asm.tree.InsnList();
                extra.add(new VarInsnNode(Opcodes.ALOAD, 1));
                extra.add(new VarInsnNode(Opcodes.ALOAD, 2));
                extra.add(new VarInsnNode(Opcodes.ALOAD, 7));
                extra.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/util/math/BlockPos", "func_177972_a", "(Lnet/minecraft/util/EnumFacing;)Lnet/minecraft/util/math/BlockPos;", false));
                extra.add(new VarInsnNode(Opcodes.ALOAD, 7));
                extra.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/util/EnumFacing", "func_176734_d", "()Lnet/minecraft/util/EnumFacing;", false));
                m.instructions.insertBefore(call, extra);
                m.instructions.set(call, new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BLOCK, "getFireSpreadSpeed", FIRE_RATE, false));
                return true;
            }
        }
        return false;
    }

    /** The Forge overload moves the vanilla burn method body and adds a face parameter to its initial lookup. */
    private static boolean addBurnMethod(ClassNode node) {
        if (!missing(node, "tryCatchFire", BURN)) return false;
        MethodNode old = node.methods.stream().filter(m -> m.name.equals("func_176536_a") && m.desc.equals(OLD_BURN)).findFirst().orElse(null);
        if (old == null) return false;
        var copy = new MethodNode(old.access, "tryCatchFire", BURN, null, old.exceptions.toArray(String[]::new));
        old.accept(copy);
        for (var i : copy.instructions.toArray()) {
            if (i instanceof VarInsnNode v && v.var >= 6) v.var++;
            else if (i instanceof IincInsnNode inc && inc.var >= 6) inc.var++;
            else if (i instanceof FrameNode frame && frame.local != null && frame.local.size() >= 6) frame.local.add(6, "net/minecraft/util/EnumFacing");
        }
        if (copy.localVariables != null) for (var local : copy.localVariables) if (local.index >= 6) local.index++;
        for (var i : copy.instructions.toArray()) if (i instanceof MethodInsnNode call && call.owner.equals(FIRE)
                && call.name.equals("func_176532_c") && call.desc.equals("(Lnet/minecraft/block/Block;)I")) {
            AbstractInsnNode start = call;
            for (int n = 0; n < 5 && start != null; n++) start = previous(start);
            if (!(start instanceof VarInsnNode v) || v.getOpcode() != Opcodes.ALOAD || v.var != 0) return false;
            copy.instructions.remove(start);
            var extra = new org.objectweb.asm.tree.InsnList();
            extra.add(new VarInsnNode(Opcodes.ALOAD, 1));
            extra.add(new VarInsnNode(Opcodes.ALOAD, 2));
            extra.add(new VarInsnNode(Opcodes.ALOAD, 6));
            copy.instructions.insertBefore(call, extra);
            copy.instructions.set(call, new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BLOCK, "getFlammability", FIRE_RATE, false));
            node.methods.add(copy);
            return true;
        }
        return false;
    }

    private static AbstractInsnNode previous(AbstractInsnNode insn) {
        do { insn = insn.getPrevious(); } while (insn != null && insn.getOpcode() < 0);
        return insn;
    }
}
