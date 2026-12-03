package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

class ForeignLoaderAnnotations1201Test {
    @Test
    void neoForgeAnnotationsOfAForgeBuildAreDroppedAndForgeOnesKept() {
        ClassWriter w = new ClassWriter(0);
        w.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "x/Leftover", null, "java/lang/Object", null);
        w.visitAnnotation("Lnet/neoforged/fml/common/EventBusSubscriber;", true).visitEnd();
        w.visitAnnotation("Lnet/minecraftforge/fml/common/Mod$EventBusSubscriber;", true).visitEnd();
        var m = w.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "on", "()V", null, null);
        m.visitAnnotation("Lnet/neoforged/bus/api/SubscribeEvent;", true).visitEnd();
        m.visitEnd();
        w.visitEnd();
        ClassNode node = new ClassNode();
        new ClassReader(w.toByteArray()).accept(new ForeignLoaderAnnotations1201(node), 0);
        assertEquals(1, node.visibleAnnotations.size());
        assertEquals("Lnet/minecraftforge/fml/common/Mod$EventBusSubscriber;", node.visibleAnnotations.get(0).desc);
        assertNull(node.methods.get(0).visibleAnnotations);
    }
}
