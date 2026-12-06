package org.kylepitcock.legacyconnector.mixinplugin;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ConstantDynamic;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.ClassInfo;

/** Mixin's game-layer bytecode provider cannot see ASM in ModLauncher's bootstrap layer. Populate its member
 * index from the actual running ASM classes before it resolves calls made by a translated mixin. */
final class AsmMixinMetadata {
    private static final Set<String> indexed = new HashSet<>();
    private static Method fromClassNode;

    static synchronized void prepare(IMixinInfo mixin) throws ReflectiveOperationException, IOException {
        for (String owner : referencedAsmTypes(mixin.getClassNode(ClassReader.SKIP_DEBUG))) index(owner);
    }

    /** Include signatures as well as instruction owners: Mixin resolves handler descriptors before merging them. */
    static Set<String> referencedAsmTypes(ClassNode node) {
        Set<String> names = new HashSet<>();
        addName(names, node.superName);
        node.interfaces.forEach(name -> addName(names, name));
        for (var field : node.fields) addDescriptor(names, field.desc);
        for (var method : node.methods) {
            addDescriptor(names, method.desc);
            if (method.exceptions != null) method.exceptions.forEach(name -> addName(names, name));
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call) {
                    addName(names, call.owner);
                    addDescriptor(names, call.desc);
                } else if (instruction instanceof FieldInsnNode field) {
                    addName(names, field.owner);
                    addDescriptor(names, field.desc);
                } else if (instruction instanceof TypeInsnNode type) {
                    if (type.desc.startsWith("[")) addDescriptor(names, type.desc);
                    else addName(names, type.desc);
                } else if (instruction instanceof MultiANewArrayInsnNode array) {
                    addDescriptor(names, array.desc);
                } else if (instruction instanceof LdcInsnNode ldc) {
                    addConstant(names, ldc.cst);
                } else if (instruction instanceof InvokeDynamicInsnNode dynamic) {
                    addDescriptor(names, dynamic.desc);
                    addConstant(names, dynamic.bsm);
                    for (Object arg : dynamic.bsmArgs) addConstant(names, arg);
                }
            }
        }
        return names;
    }

    /** Mixin also remaps descriptors inside lambda handles, method types and nested dynamic constants. */
    private static void addConstant(Set<String> names, Object value) {
        if (value instanceof Type type) {
            addType(names, type);
        } else if (value instanceof Handle handle) {
            addName(names, handle.getOwner());
            addDescriptor(names, handle.getDesc());
        } else if (value instanceof ConstantDynamic dynamic) {
            addDescriptor(names, dynamic.getDescriptor());
            addConstant(names, dynamic.getBootstrapMethod());
            for (int i = 0; i < dynamic.getBootstrapMethodArgumentCount(); i++) {
                addConstant(names, dynamic.getBootstrapMethodArgument(i));
            }
        }
    }

    private static void addDescriptor(Set<String> names, String descriptor) {
        if (descriptor != null) addType(names, Type.getType(descriptor));
    }

    private static void addType(Set<String> names, Type type) {
        switch (type.getSort()) {
            case Type.METHOD -> {
                for (Type argument : type.getArgumentTypes()) addType(names, argument);
                addType(names, type.getReturnType());
            }
            case Type.ARRAY -> addType(names, type.getElementType());
            case Type.OBJECT -> addName(names, type.getInternalName());
            default -> { }
        }
    }

    private static void addName(Set<String> names, String name) {
        if (name != null && name.startsWith("org/objectweb/asm/")) names.add(name);
    }

    private static void index(String owner) throws ReflectiveOperationException, IOException {
        if (owner == null || !owner.startsWith("org/objectweb/asm/") || indexed.contains(owner)) return;
        Class<?> type = Class.forName(owner.replace('/', '.'), false, ClassReader.class.getClassLoader());
        try (var bytes = type.getResourceAsStream("/" + owner + ".class")) {
            if (bytes == null) return;
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            if (fromClassNode == null) {
                fromClassNode = ClassInfo.class.getDeclaredMethod("fromClassNode", ClassNode.class);
                fromClassNode.setAccessible(true);
            }
            fromClassNode.invoke(null, node);
            indexed.add(owner);
            index(node.superName);
            for (String iface : node.interfaces) index(iface);
        }
    }

    private AsmMixinMetadata() {}
}
