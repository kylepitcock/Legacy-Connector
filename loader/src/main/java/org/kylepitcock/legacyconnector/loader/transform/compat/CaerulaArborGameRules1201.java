package org.kylepitcock.legacyconnector.loader.transform.compat;

import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Initializes Caerula Arbor's generated game-rule class during mod startup. */
public final class CaerulaArborGameRules1201 implements Opcodes {
    private static final String MOD_ID = "caerula_arbor";
    private static final String MAIN_CLASS = "net/mcreator/caerulaarbor/CaerulaArborMod";
    private static final String RULES_CLASS = "net/mcreator/caerulaarbor/init/CaerulaArborModGameRules";
    private static final String RULE_KEY = "Lnet/minecraft/world/level/GameRules$Key;";

    private CaerulaArborGameRules1201() {}

    public static boolean accepts(Set<String> modIds) {
        return modIds.contains(MOD_ID);
    }

    public static int apply(ClassNode node, Set<String> modIds) {
        if (!accepts(modIds) || !MAIN_CLASS.equals(node.name)) return 0;

        MethodNode constructor = node.methods.stream()
                .filter(method -> method.name.equals("<init>") && method.desc.equals("()V"))
                .findFirst().orElse(null);
        if (constructor == null) return 0;

        for (AbstractInsnNode instruction : constructor.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode field && field.getOpcode() == GETSTATIC
                    && field.owner.equals(RULES_CLASS) && field.name.equals("NATURAL_EVOLUTION")
                    && field.desc.equals(RULE_KEY)) {
                return 0;
            }
        }

        for (AbstractInsnNode instruction : constructor.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode call && call.getOpcode() == INVOKESPECIAL
                    && call.owner.equals("java/lang/Object") && call.name.equals("<init>")
                    && call.desc.equals("()V")) {
                constructor.instructions.insert(call, new FieldInsnNode(GETSTATIC, RULES_CLASS, "NATURAL_EVOLUTION", RULE_KEY));
                constructor.instructions.insert(call.getNext(), new InsnNode(POP));
                return 1;
            }
        }
        return 0;
    }
}
