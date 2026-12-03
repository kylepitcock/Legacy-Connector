package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.ClassNode;

class LegacyAsmVisitorApiTest implements Opcodes {
    record Example(int value) {}

    private static byte[] visitor() {
        ClassWriter w = new ClassWriter(0);
        w.visit(V1_8, ACC_PUBLIC, "fixture/OldVisitor", null, "org/objectweb/asm/ClassVisitor", null);
        MethodVisitor m = w.visitMethod(ACC_PUBLIC, "<init>", "(Lorg/objectweb/asm/ClassVisitor;)V", null, null);
        m.visitCode(); m.visitVarInsn(ALOAD, 0); m.visitLdcInsn(ASM5); m.visitVarInsn(ALOAD, 1);
        m.visitMethodInsn(INVOKESPECIAL, "org/objectweb/asm/ClassVisitor", "<init>", "(ILorg/objectweb/asm/ClassVisitor;)V", false);
        m.visitInsn(RETURN); m.visitMaxs(3, 2); m.visitEnd(); w.visitEnd();
        return w.toByteArray();
    }

    private static ClassVisitor instantiate(byte[] bytes) throws Exception {
        class FixtureLoader extends ClassLoader {
            FixtureLoader() { super(LegacyAsmVisitorApiTest.class.getClassLoader()); }
            Class<?> define() { return defineClass("fixture.OldVisitor", bytes, 0, bytes.length); }
        }
        return (ClassVisitor) new FixtureLoader().define().getConstructor(ClassVisitor.class).newInstance(new ClassWriter(0));
    }

    @Test void forwardsRecordsAndModulesThroughOldVisitors() throws Exception {
        byte[] record = new ClassReader(Example.class.getName()).b;
        ClassWriter moduleWriter = new ClassWriter(0);
        moduleWriter.visit(V9, ACC_MODULE, "module-info", null, null, null);
        moduleWriter.visitModule("fixture", 0, null).visitEnd(); moduleWriter.visitEnd();
        byte[] module = moduleWriter.toByteArray();
        assertThrows(UnsupportedOperationException.class, () -> new ClassReader(record).accept(instantiate(visitor()), 0));
        assertThrows(UnsupportedOperationException.class, () -> new ClassReader(module).accept(instantiate(visitor()), 0));
        ClassNode runtime = new ClassNode();
        new ClassReader(visitor()).accept(runtime, 0);
        assertTrue(LegacyAsmVisitorApi.upgrade(runtime));
        assertFalse(LegacyAsmVisitorApi.upgrade(runtime));
        ClassWriter runtimeWriter = new ClassWriter(0);
        runtime.accept(runtimeWriter);
        assertDoesNotThrow(() -> new ClassReader(record).accept(instantiate(runtimeWriter.toByteArray()), 0));
        byte[] upgraded = LegacyAsmVisitorApi.upgrade(visitor());
        assertDoesNotThrow(() -> new ClassReader(record).accept(instantiate(upgraded), 0));
        assertDoesNotThrow(() -> new ClassReader(module).accept(instantiate(upgraded), 0));
    }
}
