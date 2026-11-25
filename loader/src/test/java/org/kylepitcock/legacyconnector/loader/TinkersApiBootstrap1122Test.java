package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.kylepitcock.legacyconnector.loader.transform.compat.TinkersApiBootstrap1122;

class TinkersApiBootstrap1122Test {
    private static final String TCONSTRUCT = "slimeknights/tconstruct/TConstruct";
    private static final String MANAGER = "slimeknights/mantle/pulsar/control/PulseManager";
    private static final String PULSE = "slimeknights/tconstruct/modules/tools/ToolPulse";
    private static final String BOOK = "slimeknights/tconstruct/library/book/TinkerBook";

    @Test void doesNotStartOldContentWhenNativeFoundryOwnsTheGame() {
        ClassNode node = new ClassNode(Opcodes.ASM9);
        node.name = TCONSTRUCT;
        MethodNode clinit = new MethodNode(Opcodes.ASM9, Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        clinit.instructions.add(new FieldInsnNode(Opcodes.GETSTATIC, TCONSTRUCT, "pulseManager", "L" + MANAGER + ";"));
        clinit.instructions.add(new TypeInsnNode(Opcodes.NEW, PULSE));
        clinit.instructions.add(new InsnNode(Opcodes.DUP));
        clinit.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, PULSE, "<init>", "()V", false));
        clinit.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, MANAGER, "registerPulse", "(Ljava/lang/Object;)V", false));
        clinit.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BOOK, "init", "()V", false));
        clinit.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(clinit);

        TinkersApiBootstrap1122.isolate("modernfoundry", node);

        assertFalse(hasCall(clinit, MANAGER, "registerPulse"));
        assertFalse(hasCall(clinit, BOOK, "init"));
        assertEquals(1, clinit.instructions.size(), "only RETURN remains in the isolated class initializer");
    }

    @Test void assumesNativeSmelteryForMaterialIntegrations() {
        ClassNode node = new ClassNode(Opcodes.ASM9);
        node.name = "slimeknights/tconstruct/library/MaterialIntegration";
        MethodNode preInit = new MethodNode(Opcodes.ASM9, Opcodes.ACC_PUBLIC, "preInit", "()V", null, null);
        preInit.instructions.add(new FieldInsnNode(Opcodes.GETSTATIC, TCONSTRUCT, "pulseManager", "L" + MANAGER + ";"));
        preInit.instructions.add(new LdcInsnNode("TinkerSmeltery"));
        preInit.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, MANAGER, "isPulseLoaded", "(Ljava/lang/String;)Z", false));
        preInit.instructions.add(new InsnNode(Opcodes.IRETURN));
        node.methods.add(preInit);

        TinkersApiBootstrap1122.isolate("modernfoundry", node);

        assertFalse(hasCall(preInit, MANAGER, "isPulseLoaded"));
        assertTrue(hasInt(preInit, Opcodes.ICONST_1));
    }

    @Test void leavesOtherNativeReplacementsAlone() {
        ClassNode node = new ClassNode(Opcodes.ASM9);
        node.name = TCONSTRUCT;
        MethodNode clinit = new MethodNode(Opcodes.ASM9, Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        clinit.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BOOK, "init", "()V", false));
        node.methods.add(clinit);

        TinkersApiBootstrap1122.isolate("other_native_tconstruct", node);

        assertTrue(hasCall(clinit, BOOK, "init"));
    }

    private static boolean hasCall(MethodNode method, String owner, String name) {
        for (var insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(owner) && call.name.equals(name)) return true;
        }
        return false;
    }

    private static boolean hasInt(MethodNode method, int opcode) {
        for (var insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == opcode) return true;
        }
        return false;
    }
}
