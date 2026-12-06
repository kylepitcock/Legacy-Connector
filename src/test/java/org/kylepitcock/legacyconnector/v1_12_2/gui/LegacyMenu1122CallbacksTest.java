package org.kylepitcock.legacyconnector.v1_12_2.gui;

import static org.junit.jupiter.api.Assertions.*;
import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

class LegacyMenu1122CallbacksTest {
    @Test void broadcastDirectlyCallsChangeDetectionOutsideCatchBlocks() throws Exception {
        String resource = "/org/kylepitcock/legacyconnector/v1_12_2/gui/LegacyMenu1122.class";
        ClassNode node = new ClassNode();
        try (InputStream bytes = getClass().getResourceAsStream(resource)) {
            assertNotNull(bytes);
            new ClassReader(bytes).accept(node, 0);
        }
        var method = node.methods.stream().filter(m -> m.name.equals("broadcastChanges") && m.desc.equals("()V")).findFirst().orElseThrow();
        for (String name : java.util.List.of("addListener", "detectAndSendChanges")) {
            var call = java.util.stream.Stream.of(method.instructions.toArray())
                    .filter(i -> i instanceof MethodInsnNode m && m.getOpcode() == Opcodes.INVOKEVIRTUAL
                            && m.owner.equals("legacyconnector/v1_12_2/net/minecraft/inventory/Container")
                            && m.name.equals(name))
                    .findFirst().orElseThrow();
            int index = method.instructions.indexOf(call);
            assertTrue(method.tryCatchBlocks.stream().noneMatch(t -> method.instructions.indexOf(t.start) <= index
                    && index < method.instructions.indexOf(t.end)), "host must not conceal container or slot failures");
        }
    }
}
