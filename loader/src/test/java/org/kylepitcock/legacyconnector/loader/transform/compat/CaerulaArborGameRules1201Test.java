package org.kylepitcock.legacyconnector.loader.transform.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

class CaerulaArborGameRules1201Test implements Opcodes {
    private static final String MAIN_CLASS = "net/mcreator/caerulaarbor/CaerulaArborMod";
    private static final String RULES_CLASS = "net/mcreator/caerulaarbor/init/CaerulaArborModGameRules";
    private static final String RULE_KEY = "Lnet/minecraft/world/level/GameRules$Key;";

    @Test
    void initializesGeneratedGameRulesInTheNoArgumentModConstructor() {
        ClassNode main = mainClass();

        assertTrue(CaerulaArborGameRules1201.accepts(Set.of("caerula_arbor")));
        assertFalse(CaerulaArborGameRules1201.accepts(Set.of("another_mod")));
        assertEquals(1, CaerulaArborGameRules1201.apply(main, Set.of("caerula_arbor")));

        MethodNode constructor = main.methods.getFirst();
        MethodInsnNode superCall = (MethodInsnNode) constructor.instructions.getFirst().getNext();
        FieldInsnNode gameRule = (FieldInsnNode) superCall.getNext();
        assertEquals(INVOKESPECIAL, superCall.getOpcode());
        assertEquals("java/lang/Object", superCall.owner);
        assertEquals(GETSTATIC, gameRule.getOpcode());
        assertEquals(RULES_CLASS, gameRule.owner);
        assertEquals("NATURAL_EVOLUTION", gameRule.name);
        assertEquals(RULE_KEY, gameRule.desc);
        assertEquals(POP, gameRule.getNext().getOpcode());
        assertEquals(0, CaerulaArborGameRules1201.apply(main, Set.of("caerula_arbor")), "transformation is idempotent");
    }

    @Test
    void leavesOtherClassesAndModIdsUnchanged() {
        ClassNode main = mainClass();
        ClassNode other = mainClass();
        other.name = "example/OtherMod";

        assertEquals(0, CaerulaArborGameRules1201.apply(main, Set.of("another_mod")));
        assertEquals(0, CaerulaArborGameRules1201.apply(other, Set.of("caerula_arbor")));
    }

    private static ClassNode mainClass() {
        ClassNode main = new ClassNode();
        main.name = MAIN_CLASS;
        main.superName = "java/lang/Object";

        MethodNode constructor = new MethodNode(ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.instructions.add(new VarInsnNode(ALOAD, 0));
        constructor.instructions.add(new MethodInsnNode(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false));
        constructor.instructions.add(new InsnNode(RETURN));
        main.methods.add(constructor);
        return main;
    }
}
