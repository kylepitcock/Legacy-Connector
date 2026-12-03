package org.kylepitcock.legacyconnector.mixinplugin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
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

}
