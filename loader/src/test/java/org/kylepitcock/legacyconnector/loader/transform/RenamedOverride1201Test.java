package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodNode;

/** A mod's override of a method Minecraft renamed gets the new name, or the game never calls it (potion effects that did nothing, #322). */
class RenamedOverride1201Test implements Opcodes {
    @Test
    void effectTickConditionOverrideIsRenamed() {
        ClassNode effect = new ClassNode();
        effect.version = V17;
        effect.access = ACC_PUBLIC;
        effect.name = "example/BurnEffect";
        effect.superName = "net/minecraft/world/effect/MobEffect";
        MethodNode condition = new MethodNode(ACC_PUBLIC, "isDurationEffectTick", "(II)Z", null, null);
        condition.instructions.add(new InsnNode(ICONST_1));
        condition.instructions.add(new InsnNode(IRETURN));
        effect.methods.add(condition);

        Mc1201Hierarchy hierarchy = new Mc1201Hierarchy();
        hierarchy.add(effect);
        Mc1201Migration.apply(effect, hierarchy);

        assertEquals("shouldApplyEffectTickThisTick", condition.name);
    }
}
