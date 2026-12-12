package org.kylepitcock.legacyconnector.loader.transform;

import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.InsnList;

/**
 * Forge 1.20.1 shipped Mixin 0.8.5, which tolerates a mixin class whose method bodies call a class that is not there (an optional mod's accessor interface
 * behind an "is it loaded" check). NeoForge 1.21.1's Mixin (0.8.7) resolves every member reference of a mixin class while it applies it and fails the whole
 * target class ({@code ClassNotFoundException} in {@code transformMemberReference}; Brutality's DebugRendererMixin calls Better Combat's
 * {@code MinecraftClientAccessor}, which crashed the game while the debug renderer loaded). A reference to a mixin class (a package segment "mixin") of another
 * mod that no jar of the set supplies is replaced by a throw of {@code NoClassDefFoundError}, which is what the old JVM did when (and only when) the code ran.
 */
final class ForeignMixinRef1201 {
    private ForeignMixinRef1201() {}

    /** @return replaced instructions */
    static int apply(ClassNode node, Set<String> jarClasses, Set<String> peerNames, java.util.function.Predicate<String> knownElsewhere) {
        if (!Mixin1201.isMixin(node)) return 0;
        int n = 0;
        for (MethodNode m : node.methods) {
            if (m.instructions == null) continue;
            for (AbstractInsnNode in : m.instructions.toArray()) {
                String owner;
                if (in instanceof MethodInsnNode mi) owner = mi.owner;
                else if (in instanceof FieldInsnNode fi) owner = fi.owner;
                else continue;
                if (!foreignMixin(owner, jarClasses, peerNames, knownElsewhere)) continue;
                InsnList throwIt = new InsnList();
                throwIt.add(new TypeInsnNode(Opcodes.NEW, "java/lang/NoClassDefFoundError"));
                throwIt.add(new InsnNode(Opcodes.DUP));
                throwIt.add(new LdcInsnNode(owner));
                throwIt.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "java/lang/NoClassDefFoundError", "<init>", "(Ljava/lang/String;)V", false));
                throwIt.add(new InsnNode(Opcodes.ATHROW));
                m.instructions.insertBefore(in, throwIt);
                m.instructions.remove(in);
                n++;
            }
        }
        return n;
    }

    private static boolean foreignMixin(String owner, Set<String> jarClasses, Set<String> peerNames, java.util.function.Predicate<String> knownElsewhere) {
        if (owner.startsWith("[") || !(owner.contains("/mixin/") || owner.contains("/mixins/"))) return false;
        if (owner.startsWith("org/spongepowered/") || owner.startsWith("com/llamalad7/") || owner.startsWith("net/minecraft/") || owner.startsWith("net/neoforged/")) return false;
        return !jarClasses.contains(owner) && !peerNames.contains(owner) && !knownElsewhere.test(owner);
    }
}
