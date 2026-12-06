package org.kylepitcock.legacyconnector.loader.transform;

import java.nio.file.Path;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Captures supported configuration requests while a coremod runs in the isolated staging loader.
 * A host must register these configurations before relying on the resulting transformers. */
public final class StagedMixinRegistrations {
    public record Request(Path owner, String configuration) {}
    private record Scope(Path owner, List<Request> requests) {}
    private static final ThreadLocal<Scope> SCOPE = new ThreadLocal<>();
    private static final String MIXINS = "org/spongepowered/asm/mixin/Mixins";
    private static final String BRIDGE = "org/kylepitcock/legacyconnector/loader/transform/StagedMixinRegistrations";

    private StagedMixinRegistrations() {}

    static void begin(Path owner, List<Request> requests) { SCOPE.set(new Scope(owner, requests)); }
    static void end() { SCOPE.remove(); }

    public static void addConfiguration(String configuration) {
        Scope scope = SCOPE.get();
        if (scope == null) throw new IllegalStateException("Mixin configuration requested outside coremod staging");
        if (configuration == null || configuration.isBlank()) throw new IllegalArgumentException("Empty mixin configuration");
        scope.requests().add(new Request(scope.owner(), configuration));
    }

    public static void addConfigurations(String... configurations) {
        for (String configuration : configurations) addConfiguration(configuration);
    }

    static byte[] redirect(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(0);
        boolean[] changed = {false};
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor next = super.visitMethod(access, name, descriptor, signature, exceptions);
                return new MethodVisitor(Opcodes.ASM9, next) {
                    @Override public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean itf) {
                        boolean capture = opcode == Opcodes.INVOKESTATIC && owner.equals(MIXINS)
                                && ((method.equals("addConfiguration") && desc.equals("(Ljava/lang/String;)V"))
                                || (method.equals("addConfigurations") && desc.equals("([Ljava/lang/String;)V")));
                        if (capture) changed[0] = true;
                        super.visitMethodInsn(opcode, capture ? BRIDGE : owner, method, desc, itf);
                    }
                };
            }
        }, 0);
        return changed[0] ? writer.toByteArray() : bytes;
    }
}
