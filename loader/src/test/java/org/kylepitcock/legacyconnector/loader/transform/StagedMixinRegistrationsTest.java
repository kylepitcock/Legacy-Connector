package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

class StagedMixinRegistrationsTest {
    @Test void capturesDirectRegistrationCallsAndRequiresAnActiveScope() throws Exception {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "example/Registration", null, "java/lang/Object", null);
        var method = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "queue", "()V", null, null);
        method.visitCode();
        method.visitLdcInsn("example.json");
        method.visitMethodInsn(Opcodes.INVOKESTATIC, "org/spongepowered/asm/mixin/Mixins", "addConfiguration", "(Ljava/lang/String;)V", false);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(1, 0);
        method.visitEnd();
        writer.visitEnd();
        byte[] rewritten = StagedMixinRegistrations.redirect(writer.toByteArray());
        class Loader extends ClassLoader { Class<?> define() { return defineClass("example.Registration", rewritten, 0, rewritten.length); } }
        var queue = new Loader().define().getMethod("queue");
        var requests = new ArrayList<StagedMixinRegistrations.Request>();
        Path owner = Path.of("example.jar");
        StagedMixinRegistrations.begin(owner, requests);
        try { queue.invoke(null); } finally { StagedMixinRegistrations.end(); }
        assertEquals(java.util.List.of(new StagedMixinRegistrations.Request(owner, "example.json")), requests);
        assertInstanceOf(IllegalStateException.class, assertThrows(java.lang.reflect.InvocationTargetException.class, () -> queue.invoke(null)).getCause());
    }
}
