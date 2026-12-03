package org.kylepitcock.legacyconnector.mixinplugin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.ConstantDynamic;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MethodInsnNode;

class AsmMixinMetadataTest {
    @Test
    void indexesTypesUsedOnlyInMixinMethodDescriptors() {
        ClassNode mixin = new ClassNode();
        mixin.superName = "java/lang/Object";
        MethodNode handler = new MethodNode(Opcodes.ACC_PRIVATE, "handler",
                "(Ljava/lang/Object;Lorg/objectweb/asm/ClassWriter;[[Lorg/objectweb/asm/Label;)V", null, null);
        handler.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                "org/objectweb/asm/commons/GeneratorAdapter", "visitInsn", "(I)V", false));
        mixin.methods.add(handler);

        assertEquals(Set.of("org/objectweb/asm/ClassWriter", "org/objectweb/asm/Label",
                "org/objectweb/asm/commons/GeneratorAdapter"), AsmMixinMetadata.referencedAsmTypes(mixin));
    }

    @Test
    void indexesLambdaHandlesMethodTypesAndNestedConstants() {
        ClassNode mixin = new ClassNode();
        MethodNode handler = new MethodNode(Opcodes.ACC_PRIVATE, "handler", "()V", null, null);
        Handle bootstrap = new Handle(Opcodes.H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory", "metafactory", "()V", false);
        Handle method = new Handle(Opcodes.H_INVOKEVIRTUAL, "org/objectweb/asm/ClassWriter", "visitAnnotation",
                "(Ljava/lang/String;Z)Lorg/objectweb/asm/AnnotationVisitor;", false);
        handler.instructions.add(new InvokeDynamicInsnNode("apply", "(Lorg/objectweb/asm/ClassWriter;)Ljava/util/function/BiFunction;",
                bootstrap, method, Type.getMethodType("(Ljava/lang/String;Ljava/lang/Boolean;)Lorg/objectweb/asm/AnnotationVisitor;")));
        ConstantDynamic inner = new ConstantDynamic("inner", "Lorg/objectweb/asm/Type;", bootstrap,
                Type.getType("Lorg/objectweb/asm/Label;"));
        handler.instructions.add(new LdcInsnNode(new ConstantDynamic("outer", "Ljava/lang/Object;", bootstrap, inner)));
        mixin.methods.add(handler);
        assertEquals(Set.of("org/objectweb/asm/ClassWriter", "org/objectweb/asm/AnnotationVisitor",
                "org/objectweb/asm/Type", "org/objectweb/asm/Label"), AsmMixinMetadata.referencedAsmTypes(mixin));
    }
}
