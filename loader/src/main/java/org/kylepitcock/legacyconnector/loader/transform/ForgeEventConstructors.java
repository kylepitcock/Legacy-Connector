package org.kylepitcock.legacyconnector.loader.transform;

import org.kylepitcock.legacyconnector.loader.shim.ClassInfo;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** The Forge event transformer supplied this constructor to mod events as well as to Forge's own events. */
public final class ForgeEventConstructors {
    private ForgeEventConstructors() {}

    static void apply(ClassNode node, Hierarchy hierarchy, String event) {
        ClassInfo info = hierarchy.find(node.name);
        if (node.superName == null || info.hasMethod("<init>", "()V") || hasEnclosingInstance(info)) return;
        if (!hierarchy.isSubclassOf(node.superName, event)) return;
        // A parent event in another translated jar receives the same constructor. A declared
        // constructor still has to be callable, and inner events still need their outer instance.
        for (ClassInfo parent = hierarchy.find(node.superName); parent != null; parent = hierarchy.find(parent.superName)) {
            Integer access = parent.methods.get("<init>()V");
            if (access != null) {
                if ((access & Opcodes.ACC_PRIVATE) != 0) return;
                if ((access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) == 0
                        && !packageName(parent.name).equals(packageName(info.name))) return;
                append(node);
                hierarchy.addLocal(ClassInfo.of(node));
                return;
            }
            if (parent.name.equals(event) || hasEnclosingInstance(parent)) return;
            info = parent;
        }
    }

    private static String packageName(String internalName) {
        return internalName.substring(0, Math.max(0, internalName.lastIndexOf('/')));
    }

    private static boolean hasEnclosingInstance(ClassInfo info) {
        return info.fields.keySet().stream().anyMatch(name -> name.startsWith("this$"));
    }

    public static void append(ClassNode node) {
        MethodNode init = new MethodNode(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        init.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, "<init>", "()V", false));
        init.instructions.add(new InsnNode(Opcodes.RETURN));
        init.maxStack = 1;
        init.maxLocals = 1;
        node.methods.add(init);
    }
}
