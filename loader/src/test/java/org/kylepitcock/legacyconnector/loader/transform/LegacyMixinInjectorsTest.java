package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

class LegacyMixinInjectorsTest {
    private static final String CAPTURE = "Lorg/spongepowered/asm/mixin/injection/callback/LocalCapture;";

    @Test
    void hardInjectorsOfALegacyMixinBecomeSoft() {
        ClassNode mixin = new ClassNode();
        mixin.name = "mod/MixinSomething";
        mixin.invisibleAnnotations = new ArrayList<>(List.of(new AnnotationNode("Lorg/spongepowered/asm/mixin/Mixin;")));
        MethodNode method = new MethodNode(Opcodes.ACC_PRIVATE, "onLoad", "()V", null, null);
        AnnotationNode inject = new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;");
        inject.values = new ArrayList<>(Arrays.asList("require", 1, "locals", new String[] {CAPTURE, "CAPTURE_FAILHARD"}));
        method.visibleAnnotations = new ArrayList<>(List.of(inject));
        mixin.methods.add(method);

        assertEquals(2, LegacyMixinConfigs.relaxInjectors(mixin));
        assertEquals(0, inject.values.get(1));
        assertArrayEquals(new String[] {CAPTURE, "CAPTURE_FAILSOFT"}, (String[]) inject.values.get(3));
    }

    @Test
    void otherClassesAreLeftAlone() {
        ClassNode plain = new ClassNode();
        plain.name = "mod/Plain";
        assertEquals(0, LegacyMixinConfigs.relaxInjectors(plain));
    }
}
