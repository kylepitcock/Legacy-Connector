package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.InvocationTargetException;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.loader.shim.ShimIndex;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.ClassNode;

class AbsentAllocationFramesTest {
    @Test void skippedOptionalConstructorStillVerifiesAcrossArgumentBranches() throws Exception {
        ClassWriter original = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        original.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "example/OptionalPath", null, "java/lang/Object", null);
        var m = original.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "run", "(Z)V", null, null);
        Label end = new Label(), second = new Label(), ready = new Label();
        m.visitCode();
        m.visitVarInsn(Opcodes.ILOAD, 0);
        m.visitJumpInsn(Opcodes.IFEQ, end);
        // The absent field causes the first throw. The allocation is then removed from its dead tail.
        m.visitFieldInsn(Opcodes.GETSTATIC, "missing/Library", "config", "I");
        m.visitInsn(Opcodes.POP);
        m.visitTypeInsn(Opcodes.NEW, "missing/Optional");
        m.visitInsn(Opcodes.DUP);
        m.visitVarInsn(Opcodes.ILOAD, 0);
        m.visitJumpInsn(Opcodes.IFEQ, second);
        m.visitInsn(Opcodes.ICONST_1);
        m.visitJumpInsn(Opcodes.GOTO, ready);
        m.visitLabel(second);
        m.visitInsn(Opcodes.ICONST_0);
        m.visitLabel(ready);
        m.visitMethodInsn(Opcodes.INVOKESPECIAL, "missing/Optional", "<init>", "(I)V", false);
        m.visitInsn(Opcodes.POP);
        m.visitLabel(end);
        m.visitInsn(Opcodes.RETURN);
        m.visitMaxs(0, 0);
        m.visitEnd();
        original.visitEnd();
        ClassNode node = new ClassNode();
        new ClassReader(original.toByteArray()).accept(node, 0);
        var h = new Hierarchy(ShimIndex.empty(), getClass().getClassLoader());
        assertEquals(1, AbsentDependencyStubber.apply(node, h));
        var result = new ClassWriter(0);
        node.accept(result);
        byte[] bytes = result.toByteArray();
        Class<?> cls = new ClassLoader() {
            Class<?> load() { return defineClass("example.OptionalPath", bytes, 0, bytes.length); }
        }.load();
        var run = cls.getMethod("run", boolean.class);
        run.invoke(null, false);
        var e = assertThrows(InvocationTargetException.class, () -> run.invoke(null, true));
        assertInstanceOf(NoClassDefFoundError.class, e.getCause());
    }
}
