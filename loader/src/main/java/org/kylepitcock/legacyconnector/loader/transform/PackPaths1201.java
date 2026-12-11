package org.kylepitcock.legacyconnector.loader.transform;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * A mod's own {@code PackResources} (a built-in or generated pack, Berezka API's) answers for data under the 1.20.1 directory names. Its
 * {@code getResource} and {@code listResources} are renamed and replaced by bridges that translate the request and the listed locations
 * ({@code PackPaths1201} of the runtime).
 */
final class PackPaths1201 {
    static final String PACK = "net/minecraft/server/packs/PackResources";
    static final String HELPER = "org/kylepitcock/legacyconnector/v1_20_1/migrate/PackPaths1201";
    static final String GET_DESC = "(Lnet/minecraft/server/packs/PackType;Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/server/packs/resources/IoSupplier;";
    static final String LIST_DESC = "(Lnet/minecraft/server/packs/PackType;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/server/packs/PackResources$ResourceOutput;)V";
    static final String OUT = "Lnet/minecraft/server/packs/PackResources$ResourceOutput;";

    private PackPaths1201() {}

    static int apply(ClassNode node) {
        if (!node.interfaces.contains(PACK) || (node.access & (Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT)) != 0) return 0;
        MethodNode get = find(node, "getResource", GET_DESC);
        MethodNode list = find(node, "listResources", LIST_DESC);
        if (get == null && list == null) return 0;
        int n = 0;
        if (get != null) {
            get.name = "mcc$getResource0";
            get.access = (get.access & ~(Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PRIVATE;
            MethodNode b = new MethodNode(Opcodes.ACC_PUBLIC, "getResource", GET_DESC, null, null);
            InsnList i = b.instructions;
            i.add(new VarInsnNode(Opcodes.ALOAD, 0));
            i.add(new VarInsnNode(Opcodes.ALOAD, 1));
            i.add(new VarInsnNode(Opcodes.ALOAD, 1));
            i.add(new VarInsnNode(Opcodes.ALOAD, 2));
            i.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "location",
                    "(Lnet/minecraft/server/packs/PackType;Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/resources/ResourceLocation;", false));
            i.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.name, "mcc$getResource0", GET_DESC, false));
            i.add(new org.objectweb.asm.tree.InsnNode(Opcodes.ARETURN));
            b.maxStack = 4;
            b.maxLocals = 3;
            node.methods.add(b);
            n++;
        }
        if (list != null) {
            list.name = "mcc$listResources0";
            list.access = (list.access & ~(Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PRIVATE;
            MethodNode b = new MethodNode(Opcodes.ACC_PUBLIC, "listResources", LIST_DESC, null, null);
            InsnList i = b.instructions;
            i.add(new VarInsnNode(Opcodes.ALOAD, 0));
            i.add(new VarInsnNode(Opcodes.ALOAD, 1));
            i.add(new VarInsnNode(Opcodes.ALOAD, 2));
            i.add(new VarInsnNode(Opcodes.ALOAD, 1));
            i.add(new VarInsnNode(Opcodes.ALOAD, 3));
            i.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "path", "(Lnet/minecraft/server/packs/PackType;Ljava/lang/String;)Ljava/lang/String;", false));
            i.add(new VarInsnNode(Opcodes.ALOAD, 1));
            i.add(new VarInsnNode(Opcodes.ALOAD, 4));
            i.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "output",
                    "(Lnet/minecraft/server/packs/PackType;" + OUT + ")" + OUT, false));
            i.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.name, "mcc$listResources0", LIST_DESC, false));
            i.add(new org.objectweb.asm.tree.InsnNode(Opcodes.RETURN));
            b.maxStack = 6;
            b.maxLocals = 5;
            node.methods.add(b);
            n++;
        }
        return n;
    }

    private static MethodNode find(ClassNode node, String name, String desc) {
        for (MethodNode m : node.methods) {
            if (m.name.equals(name) && m.desc.equals(desc) && (m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) == 0) return m;
        }
        return null;
    }
}
