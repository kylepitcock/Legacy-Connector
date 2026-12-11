package org.kylepitcock.legacyconnector.loader.transform;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * In Forge 1.20.1 {@code BlockEntity}, {@code Entity}, {@code ItemStack} and {@code Level} extend {@code CapabilityProvider}, so mods declare
 * methods, fields and lambdas of that type and pass these objects through them (Hyperlink's {@code lambda$new$0(BlockEntity)CapabilityProvider} is
 * {@code return be}). 1.21.1's classes do not, and the facade {@code CapabilityProvider} is an abstract class: the verifier rejects the
 * {@code areturn} ("Bad return type"). In value positions of a class that does not extend it (descriptors of its own methods, fields, call and
 * invokedynamic descriptors, frames) the type becomes {@code Object}; capability access goes through {@code Caps1201}, which takes {@code Object}.
 * The owner of a call on it is kept (a call on it fails at run time, as before, not at verification).
 */
final class CapabilityProviderValues1201 {
    static final String PROVIDER = "legacyconnector/v1_20_1/net/minecraftforge/common/capabilities/CapabilityProvider";
    private static final String L = "L" + PROVIDER + ";";
    private static final String OBJECT = "java/lang/Object";

    private CapabilityProviderValues1201() {}

    static int apply(ClassNode node, Set<String> jarClasses) {
        if (PROVIDER.equals(node.name) || PROVIDER.equals(node.superName)) return 0;
        int n = 0;
        for (FieldNode f : node.fields) {
            String d = desc(f.desc);
            if (d != f.desc) { f.desc = d; f.signature = null; n++; }
        }
        for (MethodNode m : node.methods) {
            String d = desc(m.desc);
            if (d != m.desc) { m.desc = d; m.signature = null; n++; }
            if (m.instructions == null) continue;
            for (AbstractInsnNode in : m.instructions.toArray()) {
                if (in instanceof MethodInsnNode mi) {
                    if (!jarClasses.contains(mi.owner)) continue; // a facade or game method keeps its own descriptor
                    String nd = desc(mi.desc);
                    if (nd != mi.desc) { mi.desc = nd; n++; }
                } else if (in instanceof FieldInsnNode fi) {
                    String nd = desc(fi.desc);
                    if (nd != fi.desc) { fi.desc = nd; n++; }
                } else if (in instanceof InvokeDynamicInsnNode indy) {
                    String nd = desc(indy.desc);
                    if (nd != indy.desc) { indy.desc = nd; n++; }
                    Object[] args = indy.bsmArgs;
                    for (int i = 0; i < args.length; i++) {
                        if (args[i] instanceof Type t && t.getSort() == Type.METHOD) {
                            String td = desc(t.getDescriptor());
                            if (td != t.getDescriptor()) { args[i] = Type.getMethodType(td); n++; }
                        } else if (args[i] instanceof Handle h && jarClasses.contains(h.getOwner())) {
                            String hd = desc(h.getDesc());
                            if (hd != h.getDesc()) { args[i] = new Handle(h.getTag(), h.getOwner(), h.getName(), hd, h.isInterface()); n++; }
                        }
                    }
                } else if (in instanceof FrameNode fr) {
                    n += frame(fr.local) + frame(fr.stack);
                }
            }
            if (m.localVariables != null) m.localVariables.removeIf(v -> v.desc.equals(L));
        }
        return n;
    }

    private static int frame(List<Object> types) {
        int n = 0;
        if (types == null) return 0;
        for (int i = 0; i < types.size(); i++) {
            if (PROVIDER.equals(types.get(i))) { types.set(i, OBJECT); n++; }
        }
        return n;
    }

    /** The descriptor with the provider type replaced; the same instance when it does not mention it. */
    static String desc(String d) {
        return d.contains(PROVIDER) ? d.replace(L, "Ljava/lang/Object;") : d;
    }
}
