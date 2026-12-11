package org.kylepitcock.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

class OptionalModNeedsTest {
    private static Set<OptionalModNeeds.Need> scan(String[] interfaces, Consumer<MethodVisitor> body) {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V1_6, Opcodes.ACC_PUBLIC, "test/Thing", null, "java/lang/Object", interfaces);
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_STATIC, "run", "()V", null, null);
        mv.visitCode();
        body.accept(mv);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(4, 0);
        mv.visitEnd();
        cw.visitEnd();
        Set<OptionalModNeeds.Need> found = EnumSet.noneOf(OptionalModNeeds.Need.class);
        OptionalModNeeds.scanClass(cw.toByteArray(), EnumSet.allOf(OptionalModNeeds.Need.class), found);
        return found;
    }

    private static void setSizeOn(MethodVisitor mv, String owner) {
        mv.visitInsn(Opcodes.ACONST_NULL);
        mv.visitInsn(Opcodes.FCONST_1);
        mv.visitInsn(Opcodes.FCONST_1);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "func_70105_a", "(FF)V", false);
    }

    @Test
    void resizingAPlayerNeedsPehkui() {
        assertEquals(Set.of(OptionalModNeeds.Need.PEHKUI), scan(null, mv -> setSizeOn(mv, "net/minecraft/entity/player/EntityPlayer")));
        assertEquals(Set.of(OptionalModNeeds.Need.PEHKUI), scan(null, mv -> {
            mv.visitLdcInsn("func_70105_a");
            mv.visitInsn(Opcodes.POP);
        }));
    }

    @Test
    void aMobSizingItselfDoesNot() {
        assertEquals(Set.of(), scan(null, mv -> setSizeOn(mv, "test/MyMob")));
    }

    @Test
    void wearableItemsNeedCurios() {
        assertEquals(Set.of(OptionalModNeeds.Need.CURIOS), scan(new String[] {"baubles/api/IBauble"}, mv -> {}));
        assertEquals(Set.of(), scan(new String[] {"java/lang/Runnable"}, mv -> {}));
    }
}
