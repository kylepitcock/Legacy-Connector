package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.kylepitcock.legacyconnector.loader.shim.ClassInfo;
import org.kylepitcock.legacyconnector.loader.shim.ShimIndex;
import org.kylepitcock.legacyconnector.loader.synth.SynthDemand;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** A field read with a wider type than the shim declares (1.7.2's {@code Blocks.sand}) links to the shim's field instead of an empty synthesized one. */
class NarrowerFieldLinkTest implements Opcodes {
    private static final String P7 = "legacyconnector/v1_7_10/net/minecraft/";
    private static final String BLOCK = P7 + "block/Block";
    private static final String SAND = P7 + "block/BlockSand";
    private static final String BLOCKS = P7 + "init/Blocks";

    private static ClassInfo cls(String name, String sup) {
        return new ClassInfo(name, sup, List.of(), ACC_PUBLIC);
    }

    @Test
    void widerFieldTypeLinksToTheShimsField() {
        Map<String, ClassInfo> shim = new HashMap<>();
        ClassInfo blocks = cls(BLOCKS, "java/lang/Object");
        blocks.fields.put("sand:L" + SAND + ";", ACC_PUBLIC | ACC_STATIC | ACC_FINAL);
        for (ClassInfo c : List.of(cls("java/lang/Object", null), cls(BLOCK, "java/lang/Object"), cls(SAND, BLOCK), blocks)) shim.put(c.name, c);
        Hierarchy h = new Hierarchy(new ShimIndex(shim), null, Map.of(), LegacyVersion.V1_7_10);

        ClassNode n = new ClassNode();
        n.version = V1_8;
        n.access = ACC_PUBLIC;
        n.name = "mod/Sample";
        n.superName = "java/lang/Object";
        MethodNode m = new MethodNode(ACC_PUBLIC | ACC_STATIC, "sand", "()L" + BLOCK + ";", null, null);
        n.methods.add(m);
        m.visitFieldInsn(GETSTATIC, BLOCKS, "sand", "L" + BLOCK + ";");
        m.visitInsn(ARETURN);
        h.addLocal(ClassInfo.of(n));
        ShimLinker.apply(n, h, new LinkReport(), new SynthDemand());

        List<String> reads = new ArrayList<>();
        for (AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext()) {
            if (i instanceof FieldInsnNode f) reads.add(f.owner + "." + f.name + ":" + f.desc);
        }
        assertEquals(List.of(BLOCKS + ".sand:L" + SAND + ";"), reads);
    }
}
