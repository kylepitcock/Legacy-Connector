package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

class MixinPrivateHelpers1201Test implements Opcodes {
    private static ClassNode mixin(String name) {
        ClassNode n = new ClassNode();
        n.version = V17;
        n.name = name;
        n.superName = "java/lang/Object";
        n.invisibleAnnotations = new ArrayList<>(List.of(new AnnotationNode("Lorg/spongepowered/asm/mixin/Mixin;")));
        return n;
    }

    @Test
    void privateHelperSharingANameWithAnotherMixinsPublicOneIsRenamed_issue511() {
        ClassNode spin = mixin("m/Spin");
        MethodNode priv = new MethodNode(ACC_PRIVATE, "me", "()Ljava/lang/Object;", null, null);
        priv.visibleAnnotations = new ArrayList<>(List.of(new AnnotationNode("Lorg/spongepowered/asm/mixin/Unique;")));
        priv.instructions.add(new InsnNode(ACONST_NULL));
        priv.instructions.add(new InsnNode(ARETURN));
        MethodNode user = new MethodNode(ACC_PRIVATE, "use", "()V", null, null);
        user.instructions.add(new VarInsnNode(ALOAD, 0));
        user.instructions.add(new MethodInsnNode(INVOKESPECIAL, "m/Spin", "me", "()Ljava/lang/Object;", false));
        user.instructions.add(new InsnNode(POP));
        user.instructions.add(new InsnNode(RETURN));
        spin.methods.add(priv);
        spin.methods.add(user);
        ClassNode stand = mixin("m/Stand");
        MethodNode pub = new MethodNode(ACC_PUBLIC, "me", "()Ljava/lang/Object;", null, null);
        pub.instructions.add(new InsnNode(ACONST_NULL));
        pub.instructions.add(new InsnNode(ARETURN));
        stand.methods.add(pub);
        assertEquals(1, MixinPrivateHelpers1201.apply(List.of(spin, stand)));
        assertEquals("me$Spin", priv.name);
        assertEquals("me", pub.name);
        assertEquals("me$Spin", ((MethodInsnNode) user.instructions.get(1)).name);
        assertTrue(spin.methods.contains(priv));
    }
}
