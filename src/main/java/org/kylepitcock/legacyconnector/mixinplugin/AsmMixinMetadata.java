package org.kylepitcock.legacyconnector.mixinplugin;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.ClassInfo;

/** Mixin's game-layer bytecode provider cannot see ASM in ModLauncher's bootstrap layer. Populate its member
 * index from the actual running ASM classes before it resolves calls made by a translated mixin. */
final class AsmMixinMetadata {
    private static final Set<String> indexed = new HashSet<>();
    private static Method fromClassNode;

    static synchronized void prepare(IMixinInfo mixin) throws ReflectiveOperationException, IOException {
        for (var method : mixin.getClassNode(ClassReader.SKIP_DEBUG).methods) {
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call) index(call.owner);
                else if (instruction instanceof FieldInsnNode field) index(field.owner);
            }
        }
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
