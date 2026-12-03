package org.kylepitcock.legacyconnector.loader.transform;

import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * 1.4.7 and older wrote "any damage" as -1 ({@code new ItemStack(block, 1, -1)}, {@code ingredient.getItemDamage() == -1} in a mod's own
 * recipe matching); 1.5 introduced 32767, which is what the shim, Forge's ore dictionary and the recipe translation use. So a pre-1.5 jar's
 * stacks are stored with 32767 and read back as -1: constructor and {@code setItemDamage} arguments are mapped on the way in,
 * {@code getItemDamage} on the way out. Without it the shim's constructor clamped -1 to damage 0, and a mod recipe comparing with -1 never
 * accepted the dictionary's wildcard entries (Forestry's farm blocks with {@code slabWood} showed in recipe viewers but did not craft).
 *
 * <p>Runs after {@link ShimLinker}, so constructors that took numeric ids already have their object forms.</p>
 */
public final class Wildcard147 {
    private static final String ITEM_STACK = "/net/minecraft/item/ItemStack";
    private static final String HELPER = "org/kylepitcock/legacyconnector/v1_6_4/bridge/Redirects147";

    private Wildcard147() {}

    /** @return the number of call sites rewritten */
    public static int apply(ClassNode node, LegacyVersion version) {
        if (!version.flatNames()) return 0;
        int n = 0;
        for (MethodNode method : node.methods) {
            if (method.instructions == null) continue;
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (!(insn instanceof MethodInsnNode m) || !m.owner.startsWith("legacyconnector/") || !m.owner.endsWith(ITEM_STACK)) continue;
                boolean constructor = m.name.equals("<init>") && m.desc.endsWith(";II)V");
                if (constructor || m.name.equals("setItemDamage") && m.desc.equals("(I)V")) {
                    // the damage is the last argument, so on top of the stack
                    method.instructions.insertBefore(m, new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "wildcardDamageIn", "(I)I", false));
                    n++;
                } else if (m.name.equals("getItemDamage") && m.desc.equals("()I") && m.getOpcode() == Opcodes.INVOKEVIRTUAL) {
                    m.setOpcode(Opcodes.INVOKESTATIC);
                    m.desc = "(L" + m.owner + ";)I";
                    m.owner = HELPER;
                    m.name = "wildcardDamageOut";
                    n++;
                }
            }
        }
        return n;
    }
}
