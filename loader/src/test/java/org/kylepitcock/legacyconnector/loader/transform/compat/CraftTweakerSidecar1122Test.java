package org.kylepitcock.legacyconnector.loader.transform.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.VarInsnNode;

class CraftTweakerSidecar1122Test implements Opcodes {
    private static final String ASMDATA = "(Llegacyconnector/v1_12_2/net/minecraftforge/fml/common/discovery/ASMDataTable$ASMData;)V";

    @Test
    void isolatedZenRegisterDiscoveryCatchesMissingOptionalTypes() {
        ClassNode craftTweaker = new ClassNode();
        craftTweaker.name = "crafttweaker/mc1120/CraftTweaker";
        MethodNode discovery = new MethodNode(ACC_PRIVATE | ACC_STATIC, "lambda$onPreInitialization$2", ASMDATA, null, null);
        LabelNode start = new LabelNode();
        LabelNode end = new LabelNode();
        LabelNode handler = new LabelNode();
        discovery.instructions.add(start);
        discovery.instructions.add(end);
        discovery.instructions.add(new org.objectweb.asm.tree.InsnNode(RETURN));
        discovery.instructions.add(handler);
        discovery.instructions.add(new FieldInsnNode(GETSTATIC, craftTweaker.name, "LOG", "Lorg/apache/logging/log4j/Logger;"));
        discovery.instructions.add(new VarInsnNode(ALOAD, 1));
        MethodInsnNode catching = new MethodInsnNode(INVOKEINTERFACE, "org/apache/logging/log4j/Logger", "catching",
                "(Ljava/lang/Throwable;)V", true);
        discovery.instructions.add(catching);
        discovery.instructions.add(new org.objectweb.asm.tree.InsnNode(RETURN));
        discovery.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/ClassNotFoundException"));
        craftTweaker.methods.add(discovery);

        CraftTweakerSidecar1122.apply(craftTweaker);

        assertEquals(3, discovery.tryCatchBlocks.size());
        assertTrue(discovery.tryCatchBlocks.stream().anyMatch(block ->
                "java/lang/LinkageError".equals(block.type)
                        && block.start == start && block.end == end && block.handler == handler));
        assertTrue(discovery.tryCatchBlocks.stream().anyMatch(block ->
                "java/lang/UnsupportedOperationException".equals(block.type)
                        && block.start == start && block.end == end && block.handler == handler));
        assertEquals("warn", catching.name);
        assertEquals("(Ljava/lang/Object;Ljava/lang/Throwable;)V", catching.desc);
        boolean hasSkipMessage = false;
        for (var instruction : discovery.instructions) {
            if (instruction instanceof LdcInsnNode literal
                    && "CraftTweaker skipped an API class after a discovery or binding failure".equals(literal.cst)) {
                hasSkipMessage = true;
            }
        }
        assertTrue(hasSkipMessage);
    }

    @Test
    void patchIsIdempotentAndDoesNotTouchOtherMethods() {
        ClassNode craftTweaker = new ClassNode();
        craftTweaker.name = "crafttweaker/mc1120/CraftTweaker";
        MethodNode discovery = new MethodNode(ACC_PRIVATE | ACC_STATIC, "lambda$onPreInitialization$2", ASMDATA, null, null);
        LabelNode start = new LabelNode();
        LabelNode end = new LabelNode();
        LabelNode handler = new LabelNode();
        discovery.instructions.add(start);
        discovery.instructions.add(end);
        discovery.instructions.add(new org.objectweb.asm.tree.InsnNode(RETURN));
        discovery.instructions.add(handler);
        discovery.instructions.add(new FieldInsnNode(GETSTATIC, craftTweaker.name, "LOG", "Lorg/apache/logging/log4j/Logger;"));
        discovery.instructions.add(new VarInsnNode(ALOAD, 1));
        MethodInsnNode catching = new MethodInsnNode(INVOKEINTERFACE, "org/apache/logging/log4j/Logger", "catching",
                "(Ljava/lang/Throwable;)V", true);
        discovery.instructions.add(catching);
        discovery.instructions.add(new org.objectweb.asm.tree.InsnNode(RETURN));
        discovery.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/ClassNotFoundException"));
        MethodNode unrelated = new MethodNode(ACC_PRIVATE | ACC_STATIC, "unrelated", "()V", null, null);
        craftTweaker.methods.add(discovery);
        craftTweaker.methods.add(unrelated);

        CraftTweakerSidecar1122.apply(craftTweaker);
        CraftTweakerSidecar1122.apply(craftTweaker);

        assertEquals(3, discovery.tryCatchBlocks.size());
        assertTrue(unrelated.tryCatchBlocks.isEmpty());
        assertEquals("warn", catching.name);
    }

    @Test
    void unsupportedSidedZenRegisterIsIsolatedToThatClass() {
        ClassNode zenUtils = new ClassNode();
        zenUtils.name = "youyihj/zenutils/ZenUtils";
        MethodNode discovery = new MethodNode(ACC_PRIVATE | ACC_STATIC, "lambda$readSidedZenRegisters$1",
                "(Llegacyconnector/v1_12_2/net/minecraftforge/fml/relauncher/Side;" + ASMDATA.substring(1), null, null);
        LabelNode start = new LabelNode();
        LabelNode end = new LabelNode();
        LabelNode handler = new LabelNode();
        discovery.instructions.add(start);
        discovery.instructions.add(end);
        discovery.instructions.add(new org.objectweb.asm.tree.InsnNode(RETURN));
        discovery.instructions.add(handler);
        discovery.instructions.add(new FieldInsnNode(GETSTATIC, "crafttweaker/mc1120/CraftTweaker", "LOG",
                "Lorg/apache/logging/log4j/Logger;"));
        discovery.instructions.add(new VarInsnNode(ALOAD, 7));
        MethodInsnNode catching = new MethodInsnNode(INVOKEINTERFACE, "org/apache/logging/log4j/Logger", "catching",
                "(Ljava/lang/Throwable;)V", true);
        discovery.instructions.add(catching);
        discovery.instructions.add(new org.objectweb.asm.tree.InsnNode(RETURN));
        discovery.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/ClassNotFoundException"));
        zenUtils.methods.add(discovery);

        CraftTweakerSidecar1122.apply(zenUtils);

        assertEquals(2, discovery.tryCatchBlocks.size());
        assertTrue(discovery.tryCatchBlocks.stream().anyMatch(block ->
                "java/lang/UnsupportedOperationException".equals(block.type)
                        && block.start == start && block.end == end && block.handler == handler));
        assertEquals("warn", catching.name);
        assertEquals("(Ljava/lang/Object;Ljava/lang/Throwable;)V", catching.desc);
        boolean hasSkipMessage = false;
        for (var instruction : discovery.instructions) {
            if (instruction instanceof LdcInsnNode literal
                    && "ZenUtils skipped a sided API class after a discovery or binding failure".equals(literal.cst)) {
                hasSkipMessage = true;
            }
        }
        assertTrue(hasSkipMessage);
    }
}
