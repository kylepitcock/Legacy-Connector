package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** The legacy API's root class is also its mod's bootstrap. Addons read its logger, random and pulse manager. */
public final class TinkersApiBootstrap1122 {
    private TinkersApiBootstrap1122() {}

    public static void isolate(String nativeId, ClassNode node) {
        if (!nativeId.equals("modernfoundry") && !nativeId.equals("tconstruct")) return;
        if (node.name.equals("slimeknights/tconstruct/library/MaterialIntegration")) {
            for (MethodNode method : node.methods) {
                if (!method.name.equals("preInit") || !method.desc.equals("()V")) continue;
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode call) || !call.owner.equals("slimeknights/mantle/pulsar/control/PulseManager")
                            || !call.name.equals("isPulseLoaded") || !call.desc.equals("(Ljava/lang/String;)Z")) continue;
                    AbstractInsnNode pulse = previous(call), manager = previous(pulse);
                    if (!(pulse instanceof LdcInsnNode name) || !"TinkerSmeltery".equals(name.cst)
                            || !(manager instanceof FieldInsnNode field) || field.getOpcode() != Opcodes.GETSTATIC
                            || !field.owner.equals("slimeknights/tconstruct/TConstruct") || !field.name.equals("pulseManager")) continue;
                    // The native mod always provides the smeltery. The original API otherwise strips the addon's fluid.
                    method.instructions.remove(manager);
                    method.instructions.remove(pulse);
                    method.instructions.set(call, new InsnNode(Opcodes.ICONST_1));
                }
            }
            return;
        }
        if (!node.name.equals("slimeknights/tconstruct/TConstruct")) return;
        for (MethodNode method : node.methods) {
            if (!method.name.equals("<clinit>")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode call)) continue;
                if (call.owner.equals("slimeknights/tconstruct/library/book/TinkerBook") && call.name.equals("init") && call.desc.equals("()V")) {
                    method.instructions.remove(call);
                    continue;
                }
                if (!call.owner.equals("slimeknights/mantle/pulsar/control/PulseManager")
                        || !call.name.equals("registerPulse") || !call.desc.equals("(Ljava/lang/Object;)V")) continue;
                AbstractInsnNode ctor = previous(call), dup = previous(ctor), allocation = previous(dup), field = previous(allocation);
                if (!(ctor instanceof MethodInsnNode init) || !init.name.equals("<init>") || !init.desc.equals("()V")
                        || dup == null || dup.getOpcode() != Opcodes.DUP || !(allocation instanceof TypeInsnNode type) || type.getOpcode() != Opcodes.NEW
                        || !type.desc.equals(init.owner) || !(field instanceof FieldInsnNode manager) || manager.getOpcode() != Opcodes.GETSTATIC
                        || !manager.owner.equals(node.name) || !manager.name.equals("pulseManager")) continue;
                // Remove the content-module constructor as well. Merely skipping registerPulse initializes its items.
                for (AbstractInsnNode part : new AbstractInsnNode[]{field, allocation, dup, ctor, call}) method.instructions.remove(part);
            }
        }
    }

    private static AbstractInsnNode previous(AbstractInsnNode node) {
        if (node == null) return null;
        do { node = node.getPrevious(); } while (node != null && node.getOpcode() < 0);
        return node;
    }
}
