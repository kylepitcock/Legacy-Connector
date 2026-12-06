package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** Bounded instrumentation for the original 1.12.2 ThaumcraftFix dependency check. */
public final class ThaumcraftFixProviderGate1122 {
    private static final String OWNER = "thecodex6824/thaumcraftfix/ThaumcraftFix";
    private static final String CHECK = "checkMixinDepdendency";
    private static final String WRAPPER = "legacyconnector$checkMixinDependency";
    private static final String GATE = "org/kylepitcock/legacyconnector/compat/thaumcraft/ThaumcraftFixDependencyGate";
    private ThaumcraftFixProviderGate1122() {}

    /** This experiment is bounded to the inspected mod version. */
    public static boolean eligible(org.kylepitcock.legacyconnector.loader.LegacyJar jar) {
        return jar.version == org.kylepitcock.legacyconnector.loader.LegacyVersion.V1_12_2
                && jar.mods.stream().anyMatch(mod -> "thaumcraftfix".equals(mod.legacyId)
                        && "1.12.2-1.1.11".equals(mod.version));
    }

    /** Call only when the runtime gate and its evidence producer are also installed. */
    public static boolean apply(ClassNode node) {
        if (!OWNER.equals(node.name) || node.methods.stream().anyMatch(m -> m.name.equals(WRAPPER))) return false;
        MethodNode preInit = null, original = null;
        for (MethodNode m : node.methods) {
            if (m.name.equals("preInit") && m.desc.endsWith("/FMLPreInitializationEvent;)V")) {
                if (preInit != null) return false;
                preInit = m;
            }
            if (m.name.equals(CHECK) && m.desc.equals("()V") && (m.access & Opcodes.ACC_PRIVATE) != 0) {
                if (original != null) return false;
                original = m;
            }
        }
        if (preInit == null || original == null) return false;
        MethodInsnNode call = null;
        for (AbstractInsnNode insn : preInit.instructions) {
            if (insn instanceof MethodInsnNode m && m.getOpcode() == Opcodes.INVOKESPECIAL
                    && m.owner.equals(OWNER) && m.name.equals(CHECK) && m.desc.equals("()V")) {
                if (call != null) return false;
                call = m;
            }
        }
        if (call == null) return false;
        call.name = WRAPPER;
        var wrapper = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC, WRAPPER, "()V", null, null);
        var fallback = new LabelNode();
        wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        wrapper.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GATE, "ready", "(Ljava/lang/Object;)Z", false));
        wrapper.instructions.add(new JumpInsnNode(Opcodes.IFEQ, fallback));
        wrapper.instructions.add(new InsnNode(Opcodes.RETURN));
        wrapper.instructions.add(fallback);
        wrapper.instructions.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        wrapper.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, OWNER, CHECK, "()V", false));
        wrapper.instructions.add(new InsnNode(Opcodes.RETURN));
        wrapper.maxLocals = 1;
        wrapper.maxStack = 1;
        node.methods.add(wrapper);
        return true;
    }
}
