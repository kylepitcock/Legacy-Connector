package org.kylepitcock.legacyconnector.loader.transform.compat;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipFile;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** The original chunk packet section filter has no equivalent in the native sender. */
public final class ArchitectureChunkUpdate1122 {
    private static final String OWNER = "com/elytradev/architecture/common/tile/TileArchitecture";
    private static final String UTILS = "com/elytradev/architecture/common/utils/ReflectionUtils";
    private static final String ENTRY = "legacyconnector/v1_12_2/net/minecraft/server/management/PlayerChunkMapEntry";
    private static final String FIELD_DESC = "Ljava/lang/reflect/Field;";

    private ArchitectureChunkUpdate1122() {}

    public static boolean eligible(LegacyJar jar) {
        if (jar.version != LegacyVersion.V1_12_2 || jar.mods.stream().noneMatch(m -> "architecturecraft".equals(m.legacyId))) return false;
        try (ZipFile zip = new ZipFile(jar.existing().toFile())) {
            var entry = zip.getEntry(OWNER + ".class");
            if (entry == null) return false;
            try (var in = zip.getInputStream(entry)) {
                return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes()))
                        .equals("14f0c027645af761f9a61c586ae04c07b0953089fae8614f0786d64661f6b591");
            }
        } catch (java.io.IOException | java.security.NoSuchAlgorithmException e) {
            return false;
        }
    }

    public static boolean apply(ClassNode node) {
        if (!OWNER.equals(node.name)) return false;
        MethodNode init = node.methods.stream().filter(m -> m.name.equals("<clinit>") && m.desc.equals("()V")).findFirst().orElse(null);
        MethodNode update = node.methods.stream().filter(m -> m.name.equals("markForUpdate") && m.desc.equals("()V")).findFirst().orElse(null);
        if (init == null || update == null || !init.tryCatchBlocks.isEmpty()) return false;
        List<AbstractInsnNode> code = code(init);
        if (code.size() != 7 || !(code.get(0) instanceof LdcInsnNode a) || !(a.cst instanceof String)
                || !call(code.get(1), UTILS, "classForName", "(Ljava/lang/String;)Ljava/lang/Class;")
                || !(code.get(2) instanceof LdcInsnNode b) || !(b.cst instanceof String)
                || !(code.get(3) instanceof LdcInsnNode c) || !(c.cst instanceof String)
                || !call(code.get(4), UTILS, "getFieldDef", "(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/reflect/Field;")
                || !field(code.get(5), Opcodes.PUTSTATIC) || code.get(6).getOpcode() != Opcodes.RETURN) return false;
        List<AbstractInsnNode> body = code(update);
        List<Integer> fields = new ArrayList<>();
        int updates = 0;
        for (int i = 0; i < body.size(); i++) {
            if (field(body.get(i), Opcodes.GETSTATIC)) fields.add(i);
            if (body.get(i) instanceof MethodInsnNode m && m.getOpcode() == Opcodes.INVOKEVIRTUAL && m.owner.equals(ENTRY)
                    && m.name.equals("blockChanged") && m.desc.equals("(III)V")) updates++;
        }
        if (fields.size() != 2 || updates != 1) return false;
        int first = fields.get(0), second = fields.get(1);
        if (first < 1 || first + 2 >= body.size() || second < 1 || second + 2 >= body.size()
                || !var(body.get(first - 1), Opcodes.ALOAD, 5)
                || !call(body.get(first + 1), UTILS, "getIntField", "(Ljava/lang/Object;Ljava/lang/reflect/Field;)I")
                || !var(body.get(first + 2), Opcodes.ISTORE, 6)
                || !var(body.get(second - 1), Opcodes.ALOAD, 5) || !var(body.get(second + 1), Opcodes.ILOAD, 6)
                || !call(body.get(second + 2), UTILS, "setIntField", "(Ljava/lang/Object;Ljava/lang/reflect/Field;I)V")) return false;
        for (MethodNode m : node.methods) for (AbstractInsnNode n : m.instructions) {
            if (n instanceof FieldInsnNode f && f.owner.equals(OWNER) && f.name.equals("changedSectionFilter")
                    && n != code.get(5) && n != body.get(first) && n != body.get(second)) return false;
        }
        // Keep the original local initialized for existing stack-map frames; retain blockChanged itself.
        update.instructions.set(body.get(first - 1), new InsnNode(Opcodes.ICONST_0));
        update.instructions.remove(body.get(first));
        update.instructions.remove(body.get(first + 1));
        for (int i = second - 1; i <= second + 2; i++) update.instructions.remove(body.get(i));
        for (int i = 0; i < 6; i++) init.instructions.remove(code.get(i));
        return true;
    }

    private static List<AbstractInsnNode> code(MethodNode method) {
        List<AbstractInsnNode> out = new ArrayList<>();
        for (AbstractInsnNode n : method.instructions) if (n.getOpcode() >= 0) out.add(n);
        return out;
    }
    private static boolean field(AbstractInsnNode n, int opcode) {
        return n instanceof FieldInsnNode f && f.getOpcode() == opcode && f.owner.equals(OWNER)
                && f.name.equals("changedSectionFilter") && f.desc.equals(FIELD_DESC);
    }
    private static boolean var(AbstractInsnNode n, int opcode, int index) {
        return n instanceof VarInsnNode v && v.getOpcode() == opcode && v.var == index;
    }
    private static boolean call(AbstractInsnNode n, String owner, String name, String desc) {
        return n instanceof MethodInsnNode m && m.getOpcode() == Opcodes.INVOKESTATIC
                && m.owner.equals(owner) && m.name.equals(name) && m.desc.equals(desc);
    }
}
