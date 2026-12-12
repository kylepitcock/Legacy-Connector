package org.kylepitcock.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * A private helper of a mixin ({@code @Unique private LivingEntity rdbt$this()}) that another mixin of the same mod declares non-private under the same name and
 * descriptor (the common {@code public X rdbt$this() { return (X) (Object) this; }} idiom, one per target). Both merge into the same target class: Forge's Mixin 0.8.5
 * took that, NeoForge's 0.8.7 finds the private method already merged, wants to widen it, cannot locate it in the target's class info and fails the whole target
 * class with "Meta method for X not located" (the game crashes while loading the class). Each such private helper is renamed (suffix from its mixin class) with
 * its calls, which only its own class can make.
 */
final class MixinPrivateHelpers1201 {
    private static final String UNIQUE = "Lorg/spongepowered/asm/mixin/Unique;";

    private MixinPrivateHelpers1201() {}

    /** Returns the number of renamed methods. */
    static int apply(List<ClassNode> nodes) {
        Map<String, List<ClassNode>> nonPrivate = new HashMap<>();
        List<ClassNode> mixins = new ArrayList<>();
        for (ClassNode n : nodes) {
            if (!Mixin1201.isMixin(n)) continue;
            mixins.add(n);
            for (MethodNode m : n.methods) {
                if ((m.access & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) == 0 && !m.name.startsWith("<")) nonPrivate.computeIfAbsent(m.name + m.desc, k -> new ArrayList<>()).add(n);
            }
        }
        if (nonPrivate.isEmpty()) return 0;
        int renamed = 0;
        for (ClassNode n : mixins) {
            for (MethodNode m : n.methods) {
                if ((m.access & Opcodes.ACC_PRIVATE) == 0 || (m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE)) != 0 || m.name.startsWith("<") || m.name.startsWith("lambda$")) continue;
                List<ClassNode> others = nonPrivate.get(m.name + m.desc);
                if (others == null || others.stream().allMatch(o -> o == n)) continue;
                if (!plainHelper(m)) continue;
                String to = m.name + "$" + n.name.substring(n.name.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9_]", "_");
                rename(nodes, n, m, to);
                m.name = to;
                renamed++;
            }
        }
        return renamed;
    }

    /** No mixin annotation other than @Unique (a @Shadow, @Overwrite, injector or accessor is bound by name). */
    private static boolean plainHelper(MethodNode m) {
        for (List<AnnotationNode> list : List.of(m.visibleAnnotations == null ? List.<AnnotationNode>of() : m.visibleAnnotations,
                m.invisibleAnnotations == null ? List.<AnnotationNode>of() : m.invisibleAnnotations)) {
            for (AnnotationNode a : list) if (!UNIQUE.equals(a.desc)) return false;
        }
        return true;
    }

    private static void rename(List<ClassNode> nodes, ClassNode owner, MethodNode m, String to) {
        for (ClassNode c : nodes) {
            // a private method is reachable from its own class and its nest only
            if (c != owner && !owner.name.equals(c.nestHostClass) && !c.name.equals(owner.nestHostClass)) continue;
            for (MethodNode caller : c.methods) {
                for (AbstractInsnNode in : caller.instructions) {
                    if (in instanceof MethodInsnNode mi && mi.owner.equals(owner.name) && mi.name.equals(m.name) && mi.desc.equals(m.desc)) mi.name = to;
                    else if (in instanceof InvokeDynamicInsnNode indy && indy.bsmArgs != null) {
                        for (int i = 0; i < indy.bsmArgs.length; i++) {
                            if (indy.bsmArgs[i] instanceof Handle h && h.getOwner().equals(owner.name) && h.getName().equals(m.name) && h.getDesc().equals(m.desc)) {
                                indy.bsmArgs[i] = new Handle(h.getTag(), h.getOwner(), to, h.getDesc(), h.isInterface());
                            }
                        }
                    }
                }
            }
        }
    }
}
