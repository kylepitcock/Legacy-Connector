package org.kylepitcock.legacyconnector.loader.transform;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.kylepitcock.legacyconnector.loader.shim.ClassInfo;
import org.kylepitcock.legacyconnector.loader.shim.ShimIndex;
import org.kylepitcock.legacyconnector.loader.synth.CtorChooser;
import org.kylepitcock.legacyconnector.loader.synth.SynthDemand;
import org.kylepitcock.legacyconnector.loader.synth.SynthDemand.Kind;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Post-relocation pass that makes every legacy API reference link:
 * <ol>
 *     <li>field accesses on shim classes become accessor calls where the shim models the field "virtually";</li>
 *     <li>members missing from a <em>synthesized</em> class are recorded as demand, so the generated class
 *     declares them;</li>
 *     <li>members missing from a <em>hand-written</em> shim class are redirected to generated static helpers
 *     (dynamic dispatch to a mod override where one exists, otherwise a logged default);</li>
 *     <li>constructors missing from a hand-written shim class are adapted in place to the closest real one.</li>
 * </ol>
 *
 * <p>Virtual fields exist because legacy mods read Minecraft state straight from fields
 * ({@code entity.posX}, {@code world.isRemote}) while the shim objects are views over modern objects
 * whose state lives elsewhere. A shim exposes such a field by declaring
 * {@code static T mcc$get$name(Owner)} and optionally {@code static void mcc$set$name(Owner, T)}.</p>
 */
public final class ShimLinker {
    /** Helper classes for hand-written shim class {@code X} are named {@code <synth prefix><legacy X>$$Missing}. */
    public static final String HELPER_SUFFIX = "$$Missing";

    private ShimLinker() {}

    public static int apply(ClassNode node, Hierarchy hierarchy, LinkReport report) {
        return apply(node, hierarchy, report, null);
    }

    public static int apply(ClassNode node, Hierarchy hierarchy, LinkReport report, SynthDemand demand) {
        int redirected = 0;
        report.lostOptionalInterface = owner -> {
            for (String c = owner; c != null && !c.startsWith("java/"); ) {
                if (report.optionalRemoved.contains(c + ".<interface>")) return true;
                var info = hierarchy.find(c);
                c = info == null ? null : info.superName;
            }
            return false;
        };
        report.removedInAncestor = (owner, member) -> {
            for (String c = owner; c != null && !c.startsWith("java/"); ) {
                if (report.optionalRemoved.contains(c + "." + member)) return true;
                var info = hierarchy.find(c);
                c = info == null ? null : info.superName;
            }
            return false;
        };
        report.ownClassChain = owner -> ownChain(hierarchy, owner, 0);
        for (MethodNode method : node.methods) {
            InsnList insns = method.instructions;
            for (AbstractInsnNode insn = insns.getFirst(); insn != null; insn = insn.getNext()) {
                if (demand != null) interfaceEvidence(insn, hierarchy, demand);
                if (insn instanceof FieldInsnNode f && f.getOpcode() == Opcodes.PUTSTATIC && isVanillaSingletonHolder(f.owner)
                        && f.desc.startsWith("L")) {
                    // dup; getstatic <the same field>; invokestatic adopt(Object, Object); putstatic
                    InsnList hook = new InsnList();
                    hook.add(new InsnNode(Opcodes.DUP));
                    hook.add(new FieldInsnNode(Opcodes.GETSTATIC, f.owner, f.name, f.desc));
                    hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "org/kylepitcock/legacyconnector/v1_7_10/bridge/VanillaReplacement", "adopt",
                            "(Ljava/lang/Object;Ljava/lang/Object;)V", false));
                    insns.insertBefore(f, hook);
                    method.maxStack += 3;
                } else if (insn instanceof FieldInsnNode f && (f.getOpcode() == Opcodes.GETFIELD || f.getOpcode() == Opcodes.PUTFIELD)
                        && hierarchy.isShim(f.owner) && hierarchy.find(f.owner) != null
                        && hierarchy.find(f.owner).fields.getOrDefault(f.name + ":" + f.desc, 0) != 0
                        && (hierarchy.find(f.owner).fields.get(f.name + ":" + f.desc) & Opcodes.ACC_STATIC) != 0) {
                    // An instance field access of a shim class that keeps the state in static fields (CodeChickenLib's CCRenderState.instance().brightness):
                    // the receiver is dropped and the static field read or written, so both shapes of the library reach the same state.
                    boolean get = f.getOpcode() == Opcodes.GETFIELD;
                    InsnList fix = new InsnList();
                    if (get) {
                        fix.add(new InsnNode(Opcodes.POP));
                    } else if (Type.getType(f.desc).getSize() == 2) {
                        fix.add(new InsnNode(Opcodes.DUP2_X1));
                        fix.add(new InsnNode(Opcodes.POP2));
                        fix.add(new InsnNode(Opcodes.POP));
                    } else {
                        fix.add(new InsnNode(Opcodes.SWAP));
                        fix.add(new InsnNode(Opcodes.POP));
                    }
                    FieldInsnNode stat = new FieldInsnNode(get ? Opcodes.GETSTATIC : Opcodes.PUTSTATIC, f.owner, f.name, f.desc);
                    fix.add(stat);
                    insns.insert(f, fix);
                    insns.remove(f);
                    report.adapted(f.owner, f.name + ":" + f.desc + " (instance access of a static shim field)", node.name);
                    insn = stat;
                } else if (insn instanceof FieldInsnNode f) {
                    AbstractInsnNode replacement = virtualField(f, hierarchy);
                    if (replacement != null) {
                        insns.set(f, replacement);
                        insn = replacement;
                        redirected++;
                        check(hierarchy, report, node.name, (MethodInsnNode) replacement);
                    } else if (isLegacyApi(f.owner, hierarchy) || isModClass(f.owner, hierarchy)) {
                        // Local owners matter too: `this.blockHardness` in a mod block resolves into the shim.
                        Hierarchy.Lookup l = hierarchy.resolveField(f.owner, f.name, f.desc);
                        if (l == Hierarchy.Lookup.MISSING_MEMBER && narrowerField(insns, f, hierarchy, report, node.name)) l = Hierarchy.Lookup.FOUND;
                        AbstractInsnNode fixed = demand == null ? null : missingField(f, l, hierarchy, demand, report, node.name);
                        if (fixed == null) {
                            record(report, l, node.name, f.owner, f.name + ":" + f.desc, true);
                        } else if (fixed != f) {
                            insns.set(f, fixed);
                            insn = fixed;
                        }
                    } else {
                        checkLibrary(hierarchy, report, node.name, f.owner, f.name + ":" + f.desc, hierarchy.resolveField(f.owner, f.name, f.desc));
                    }
                } else if (insn instanceof MethodInsnNode m) {
                    adaptExtensibleEnum(m, hierarchy);
                    if (demand != null && !m.owner.startsWith("[")) {
                        AbstractInsnNode fixed = missingMethod(method, m, hierarchy, demand, report, node.name);
                        if (fixed != null) {
                            insn = fixed;
                            continue;
                        }
                    }
                    AbstractInsnNode cast = relinkReturnType(m, hierarchy, report, node.name);
                    check(hierarchy, report, node.name, m);
                    if (cast != null) {
                        insns.insert(m, cast);
                        insn = cast;
                    }
                } else if (insn instanceof TypeInsnNode t) {
                    String type = t.desc.startsWith("[") ? Type.getType(t.desc).getElementType().getInternalName() : t.desc;
                    if (isShimNamespace(type) && !hierarchy.isShim(type)) report.missingClass(type, node.name);
                }
            }
        }
        // Supertypes are the most important links: a missing shim superclass fails at class load.
        if (node.superName != null && isShimNamespace(node.superName) && !hierarchy.isShim(node.superName)) {
            report.missingClass(node.superName, node.name);
        }
        for (String iface : node.interfaces) {
            if (isShimNamespace(iface) && !hierarchy.isShim(iface)) report.missingClass(iface, node.name);
            if (demand != null && hierarchy.isSynth(iface)) demand.interfaces.add(iface);
        }
        return redirected;
    }

    // Forge's generic helper erases to Enum. An extensible tier represented by a shim class
    // cannot pass that return cast, even though its constructor maintains values() and ordinal().
    private static void adaptExtensibleEnum(MethodInsnNode call, Hierarchy hierarchy) {
        if (call.getOpcode() != Opcodes.INVOKESTATIC || !call.name.equals("addEnum")
                || !call.owner.equals("legacyconnector/v1_12_2/net/minecraftforge/common/util/EnumHelper")
                || !call.desc.endsWith(")Ljava/lang/Enum;")) return;
        AbstractInsnNode next = call.getNext();
        while (next != null && next.getOpcode() < 0) next = next.getNext();
        if (!(next instanceof TypeInsnNode cast) || cast.getOpcode() != Opcodes.CHECKCAST || !hierarchy.isShim(cast.desc)) return;
        var type = hierarchy.find(cast.desc);
        if (type == null || !"java/lang/Object".equals(type.superName)
                || !type.hasMethod("values", "()[L" + cast.desc + ";")
                || !type.hasMethod("ordinal", "()I") || !type.hasMethod("name", "()Ljava/lang/String;")) return;
        call.owner = "org/kylepitcock/legacyconnector/core/LegacyEnums";
        call.name = "addClassConstant";
        call.desc = call.desc.substring(0, call.desc.indexOf(')') + 1) + "Ljava/lang/Object;";
    }

    /**
     * Usage that only an interface allows, for a type that is synthesized: {@code invokeinterface} or an interface method ref, a lambda or
     * method reference producing it (the {@code invokedynamic} descriptor returns the functional interface), or a handle to one of its
     * interface methods. Implementing it is recorded from the class header; together they decide, across the whole mod set, whether the
     * generated placeholder is an interface (everything else is a plain, extendable class).
     */
    static void interfaceEvidence(AbstractInsnNode insn, Hierarchy hierarchy, SynthDemand demand) {
        if (insn instanceof MethodInsnNode m) {
            if ((m.itf || m.getOpcode() == Opcodes.INVOKEINTERFACE) && !m.owner.startsWith("[") && hierarchy.isSynth(m.owner)) {
                demand.interfaces.add(m.owner);
            }
        } else if (insn instanceof InvokeDynamicInsnNode d) {
            Type ret = Type.getReturnType(d.desc);
            if (ret.getSort() == Type.OBJECT && hierarchy.isSynth(ret.getInternalName())) demand.interfaces.add(ret.getInternalName());
            for (Object arg : d.bsmArgs) {
                if (arg instanceof Handle h && h.isInterface() && hierarchy.isSynth(h.getOwner())) demand.interfaces.add(h.getOwner());
            }
        }
    }

    // ------------------------------------------------------------------ synthesis

    /** Classes of this jar or of a peer legacy jar. */
    private static boolean isModClass(String name, Hierarchy h) {
        return h.isLocal(name) || h.isPeer(name);
    }

    private static boolean isLegacyApi(String owner, Hierarchy h) {
        return isShimNamespace(owner) || h.isSynth(owner);
    }

    /**
     * The class a missing member gets attached to: the first legacy API class (hand-written or synthesized) on
     * the owner's superclass chain, or for interface calls on its superinterfaces. Null if the chain leaves the
     * known world (an optional dependency) or never reaches the legacy API.
     */
    static String anchor(String owner, Hierarchy h, boolean itf) {
        // Superclass chain first: a class member wins over an interface default.
        List<String> interfaces = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String c = owner;
        while (c != null && seen.add(c)) {
            if (h.isShim(c) || h.isSynth(c)) {
                if (!itf || (h.find(c).access & Opcodes.ACC_INTERFACE) != 0 || interfaces.isEmpty()) return c;
                break;
            }
            ClassInfo info = h.find(c);
            if (info == null) return null;
            interfaces.addAll(info.interfaces);
            if ((info.access & Opcodes.ACC_INTERFACE) != 0) break;
            c = info.superName;
        }
        // Then superinterfaces (an abstract mod class implementing a legacy interface it does not implement itself).
        while (!interfaces.isEmpty()) {
            String i = interfaces.remove(0);
            if (!seen.add(i)) continue;
            if (h.isShim(i) || h.isSynth(i)) return i;
            ClassInfo info = h.find(i);
            if (info != null) interfaces.addAll(info.interfaces);
        }
        return null;
    }

    public static String helperClass(String shimOwner, Hierarchy h) {
        String legacy = shimOwner.substring(shimOwner.indexOf('/', "legacyconnector/".length()) + 1);
        return h.synthPrefix() + legacy + HELPER_SUFFIX;
    }

    /**
     * A field the shim declares with a narrower type than the mod's version did (1.7.2's {@code Blocks.sand} was a
     * {@code Block}, 1.7.10's is a {@code BlockSand}): the access is relinked to the shim's field; a write casts first.
     */
    private static boolean narrowerField(InsnList insns, FieldInsnNode f, Hierarchy h, LinkReport report, String from) {
        if (!f.desc.startsWith("L")) return false;
        String wanted = f.desc.substring(1, f.desc.length() - 1);
        var info = h.find(f.owner);
        for (int depth = 0; info != null && depth < 24; depth++) {
            for (String key : info.fields.keySet()) {
                if (!key.startsWith(f.name + ":L")) continue;
                String desc = key.substring(f.name.length() + 1);
                String type = desc.substring(1, desc.length() - 1);
                if (!isSubtype(h, type, wanted, 0)) return false;
                if (f.getOpcode() == Opcodes.PUTSTATIC || f.getOpcode() == Opcodes.PUTFIELD) insns.insertBefore(f, new TypeInsnNode(Opcodes.CHECKCAST, type));
                report.adapted(f.owner, f.name + ":" + f.desc + " -> " + desc, from);
                f.desc = desc;
                return true;
            }
            info = info.superName == null ? null : h.find(info.superName);
        }
        return false;
    }

    private static AbstractInsnNode missingField(FieldInsnNode f, Hierarchy.Lookup l, Hierarchy h, SynthDemand demand, LinkReport report, String from) {
        if (l != Hierarchy.Lookup.MISSING_MEMBER && l != Hierarchy.Lookup.MISSING_CLASS) return null;
        boolean isStatic = f.getOpcode() == Opcodes.GETSTATIC || f.getOpcode() == Opcodes.PUTSTATIC;
        String anchor = anchor(f.owner, h, false);
        if (anchor == null) return null;
        if (h.isSynth(anchor)) {
            demand.add(anchor, isStatic ? Kind.STATIC_FIELD : Kind.FIELD, f.name, f.desc);
            report.stubbed(anchor, f.name + ":" + f.desc, from);
            return f; // the JVM resolves it through the owner's superclass chain
        }
        // Hand-written shim lacks the field: helper accessors backed by side storage.
        demand.add(anchor, isStatic ? Kind.HELPER_STATIC_FIELD : Kind.HELPER_FIELD, f.name, f.desc);
        report.stubbed(anchor, f.name + ":" + f.desc, from);
        String helper = helperClass(anchor, h);
        boolean get = f.getOpcode() == Opcodes.GETFIELD || f.getOpcode() == Opcodes.GETSTATIC;
        String self = isStatic ? "" : "L" + anchor + ";";
        String prefix = isStatic ? (get ? "sget$" : "sput$") : (get ? "get$" : "set$");
        String desc = get ? "(" + self + ")" + f.desc : "(" + self + f.desc + ")V";
        return new MethodInsnNode(Opcodes.INVOKESTATIC, helper, prefix + f.name, desc, false);
    }

    /** Returns the instruction that now stands where {@code m} was (possibly {@code m} itself), or null if untouched. */
    private static AbstractInsnNode missingMethod(MethodNode method, MethodInsnNode m, Hierarchy h, SynthDemand demand, LinkReport report, String from) {
        if (!isLegacyApi(m.owner, h) && !isModClass(m.owner, h)) return null;
        Hierarchy.Lookup l = h.resolveMethod(m.owner, m.name, m.desc);
        if (l == Hierarchy.Lookup.FOUND && !m.name.equals("<init>") && m.getOpcode() != Opcodes.INVOKESPECIAL && h.version() != null && h.version().forward() != null
                && h.isShim(m.owner)) {
            // The shim has the method, but the forward version's returns something else (1.6.4's FurnaceRecipes.getSmeltingList() is a map keyed
            // by item id, the 1.7.10 one by ItemStack): its facade declares the version's own under "mcc$legacy$<name>".
            String[] own = h.findFacadeMethod(m.owner, "mcc$legacy$" + m.name, m.desc, m.getOpcode() == Opcodes.INVOKESTATIC);
            if (own != null) {
                MethodInsnNode call = new MethodInsnNode(Opcodes.INVOKESTATIC, own[0], "mcc$legacy$" + m.name, own[1], false);
                method.instructions.set(m, call);
                report.adapted(m.owner, m.name + m.desc + " -> " + own[0], from);
                return call;
            }
        }
        if (l == Hierarchy.Lookup.FOUND && staticMismatch(m, h)) {
            // the shim declares it static where the call is virtual, or the other way round: the JVM would throw
            // IncompatibleClassChangeError at the call, so it links like a missing method (a stub, reported)
            Integer shimAccess = h.resolvedMethodAccess(m.owner, m.name, m.desc);
            if (m.getOpcode() == Opcodes.INVOKEVIRTUAL && shimAccess != null && (shimAccess & Opcodes.ACC_STATIC) != 0) {
                // A library's later "instance()" API over a static shim (CodeChickenLib's CCRenderState): the arguments go to temporaries, the receiver
                // is dropped and the static method called, so both shapes of the library work.
                org.objectweb.asm.Type[] args = org.objectweb.asm.Type.getArgumentTypes(m.desc);
                int base = method.maxLocals;
                org.objectweb.asm.tree.InsnList fix = new org.objectweb.asm.tree.InsnList();
                int slot = base;
                int[] slots = new int[args.length];
                for (int i = 0; i < args.length; i++) {
                    slots[i] = slot;
                    slot += args[i].getSize();
                }
                for (int i = args.length - 1; i >= 0; i--) fix.add(new org.objectweb.asm.tree.VarInsnNode(args[i].getOpcode(Opcodes.ISTORE), slots[i]));
                fix.add(new org.objectweb.asm.tree.InsnNode(Opcodes.POP));
                for (int i = 0; i < args.length; i++) fix.add(new org.objectweb.asm.tree.VarInsnNode(args[i].getOpcode(Opcodes.ILOAD), slots[i]));
                MethodInsnNode call = new MethodInsnNode(Opcodes.INVOKESTATIC, m.owner, m.name, m.desc, false);
                fix.add(call);
                method.maxLocals = slot;
                method.instructions.insert(m, fix);
                method.instructions.remove(m);
                report.adapted(m.owner, m.name + m.desc + " (instance call of a static shim method)", from);
                return call;
            }
            report.missingMember(m.owner, m.name + m.desc + " (static/instance mismatch)", from, true);
            l = Hierarchy.Lookup.MISSING_MEMBER;
        }
        if (l != Hierarchy.Lookup.MISSING_MEMBER && l != Hierarchy.Lookup.MISSING_CLASS) return null;

        if (!m.name.equals("<init>") && h.version() != null && h.version().forward() != null) {
            // A forward version's facade (legacyconnector/v1_6_4/...) supplies the legacy methods the shim lacks, e.g. World.getBlockId(III) over the id table.
            // A mod's own "super.x()" (INVOKESPECIAL) goes the same way: the receiver on the stack is the mod object and the facade method is static with
            // the receiver first, so INVOKESTATIC takes the stack as it is. The facade then implements the base behaviour: it must not call x() virtually.
            // When the plain facade method dispatches to the mod's override (getIconFromDamage reflects on the item's class), a super call must not
            // reach it: the facade then declares the base behaviour as "mcc$super$<name>", which a super call prefers over the plain form.
            String[] facade = null;
            String target = m.name;
            if (m.getOpcode() == Opcodes.INVOKESPECIAL) {
                facade = h.findFacadeMethod(m.owner, "mcc$super$" + m.name, m.desc, false);
                if (facade != null) target = "mcc$super$" + m.name;
            }
            if (facade == null) facade = h.findFacadeMethod(m.owner, m.name, m.desc, m.getOpcode() == Opcodes.INVOKESTATIC);
            if (facade != null) {
                MethodInsnNode call = new MethodInsnNode(Opcodes.INVOKESTATIC, facade[0], target, facade[1], false);
                method.instructions.set(m, call);
                report.adapted(m.owner, m.name + m.desc + " -> " + facade[0], from);
                return call;
            }
        }

        if (m.name.equals("<init>")) {
            if (h.isSynth(m.owner)) {
                demand.add(m.owner, Kind.CONSTRUCTOR, m.name, m.desc);
                report.stubbed(m.owner, m.name + m.desc, from);
                return m;
            }
            if (h.isShim(m.owner)) return adaptConstructor(method, m, h, report, from);
            return null;
        }

        // Legacy enums the shim made classes (EnumRarity, ToolMaterial...): Enum-typed parameters (compareTo(Enum)) are Object there.
        if (m.desc.contains("Ljava/lang/Enum;") && h.isShim(m.owner)) {
            String objectDesc = m.desc.replace("Ljava/lang/Enum;", "Ljava/lang/Object;");
            Hierarchy.Lookup retry = h.resolveMethod(m.owner, m.name, objectDesc);
            if (retry != Hierarchy.Lookup.MISSING_MEMBER && retry != Hierarchy.Lookup.MISSING_CLASS) {
                m.desc = objectDesc;
                return m;
            }
        }

        // A shim method that takes wider numbers (1.5.2's PathNavigate.tryMoveToXYZ(DDDF) is (DDDD) in 1.7.10): convert the arguments and call it.
        if (h.isShim(m.owner)) {
            AbstractInsnNode widened = widenedMethod(method, m, h, report, from);
            if (widened != null) return widened;
        }

        // A shim method that exists with another reference return type (Forge's OreDictionary.getOres(String, boolean) returned
        // List in later 1.7.10 builds, ArrayList in the shim): call it and narrow the result instead of stubbing it.
        if (h.isShim(m.owner)) {
            AbstractInsnNode cast = relinkReturnType(m, h, report, from, true);
            if (cast != null) {
                method.instructions.insert(m, cast);
                return m;
            }
        }

        boolean itf = m.itf || m.getOpcode() == Opcodes.INVOKEINTERFACE;
        String anchor = anchor(m.owner, h, itf);
        if (anchor == null) return null;
        if (h.isSynth(anchor)) {
            demand.add(anchor, m.getOpcode() == Opcodes.INVOKESTATIC ? Kind.STATIC_METHOD : Kind.METHOD, m.name, m.desc);
            if (itf && h.isSynth(m.owner)) demand.interfaces.add(m.owner);
            report.stubbed(anchor, m.name + m.desc, from);
            return m;
        }
        Kind kind;
        String desc;
        String name = m.name;
        switch (m.getOpcode()) {
            case Opcodes.INVOKESTATIC -> {
                kind = Kind.HELPER_STATIC;
                desc = m.desc;
                name = "static$" + m.name;
            }
            case Opcodes.INVOKESPECIAL -> {
                kind = Kind.HELPER_SPECIAL;
                desc = "(L" + anchor + ";" + m.desc.substring(1);
                name = "super$" + m.name;
            }
            default -> {
                kind = Kind.HELPER_VIRTUAL;
                desc = "(L" + anchor + ";" + m.desc.substring(1);
            }
        }
        demand.add(anchor, kind, m.name, kind == Kind.HELPER_STATIC ? m.desc : desc);
        report.stubbed(anchor, m.name + m.desc, from);
        m.setOpcode(Opcodes.INVOKESTATIC);
        m.owner = helperClass(anchor, h);
        m.name = name;
        m.desc = desc;
        m.itf = false;
        return m;
    }

    /**
     * The shim lacks {@code owner.name(desc)} but declares the same method with the same return type and the same arguments except that some
     * primitive ones are wider (or reference ones are subtypes of the declared type) (float to double, int to long...), or a number return of another type: spill the arguments, widen the differing ones, call that and convert the result. Only done when
     * exactly one such method exists on the owner's superclass chain.
     */
    private static AbstractInsnNode widenedMethod(MethodNode method, MethodInsnNode m, Hierarchy h, LinkReport report, String from) {
        if (m.getOpcode() == Opcodes.INVOKESPECIAL || m.owner.startsWith("[")) return null;
        Type[] args = Type.getArgumentTypes(m.desc);
        Type wantedRet = Type.getReturnType(m.desc);
        String found = null;
        Set<String> seen = new HashSet<>();
        for (String c = m.owner; c != null && seen.add(c); ) {
            var info = h.find(c);
            if (info == null) break;
            for (var e : info.methods.entrySet()) {
                String key = e.getKey();
                if (!key.startsWith(m.name + "(") || (e.getValue() & Opcodes.ACC_PRIVATE) != 0) continue;
                String d = key.substring(m.name.length());
                Type[] target = Type.getArgumentTypes(d);
                if (target.length != args.length || d.equals(m.desc)) continue;
                Type ret = Type.getReturnType(d);
                // An old void call may discard a newer result when the name, argument types and dispatch kind still agree.
                if (wantedRet.getSort() == Type.VOID && !ret.equals(wantedRet) && (!java.util.Arrays.equals(target, args)
                        || ((e.getValue() & Opcodes.ACC_STATIC) != 0) != (m.getOpcode() == Opcodes.INVOKESTATIC))) continue;
                if (!ret.equals(wantedRet) && returnConversion(ret, wantedRet) < 0) continue;
                boolean ok = true;
                for (int i = 0; i < args.length && ok; i++) ok = args[i].equals(target[i]) || CtorChooser.widens(args[i], target[i]) || referenceNarrower(args[i], target[i], h);
                if (!ok) continue;
                if (found != null && !found.equals(d)) return null;   // ambiguous
                found = d;
            }
            if (found != null) break;
            c = info.superName;
        }
        if (found == null) return null;
        Type[] target = Type.getArgumentTypes(found);
        InsnList pre = new InsnList();
        int[] slots = new int[args.length];
        int slot = method.maxLocals;
        for (int i = 0; i < args.length; i++) {
            slots[i] = slot;
            slot += args[i].getSize();
        }
        for (int i = args.length - 1; i >= 0; i--) pre.add(new VarInsnNode(args[i].getOpcode(Opcodes.ISTORE), slots[i]));
        int pushed = 0;
        for (int j = 0; j < args.length; j++) {
            pre.add(new VarInsnNode(args[j].getOpcode(Opcodes.ILOAD), slots[j]));
            if (CtorChooser.widens(args[j], target[j])) pre.add(new InsnNode(CtorChooser.widenOpcode(args[j], target[j])));
            pushed += target[j].getSize();
        }
        method.maxLocals = slot;
        method.maxStack += Math.max(pushed, Type.getReturnType(found).getSize() - wantedRet.getSize());
        method.instructions.insertBefore(m, pre);
        report.adapted(m.owner, m.name + m.desc + " -> " + found, from);
        m.desc = found;
        int conv = returnConversion(Type.getReturnType(found), wantedRet);
        if (conv >= 0) method.instructions.insert(m, new InsnNode(conv));
        return m;
    }

    /** A call argument of reference type {@code arg} where the shim's method declares a supertype of it (1.5.2's EntityLiving where 1.7.10 takes EntityLivingBase): passes as is. */
    private static boolean referenceNarrower(Type arg, Type target, Hierarchy h) {
        return arg.getSort() == Type.OBJECT && target.getSort() == Type.OBJECT && !target.getInternalName().equals("java/lang/Object")
                && h.isSubclassOf(arg.getInternalName(), target.getInternalName());
    }

    /** The instruction turning a returned number of type {@code from} into {@code to} (1.5.2's int damage became a float in 1.7.10), or -1. */
    private static int returnConversion(Type from, Type to) {
        int f = from.getSort(), t = to.getSort();
        if (t == Type.VOID && f != Type.VOID) return from.getSize() == 2 ? Opcodes.POP2 : Opcodes.POP;
        if (f == Type.FLOAT && t == Type.INT) return Opcodes.F2I;
        if (f == Type.DOUBLE && t == Type.INT) return Opcodes.D2I;
        if (f == Type.INT && t == Type.FLOAT) return Opcodes.I2F;
        if (f == Type.INT && t == Type.DOUBLE) return Opcodes.I2D;
        if (f == Type.FLOAT && t == Type.DOUBLE) return Opcodes.F2D;
        if (f == Type.DOUBLE && t == Type.FLOAT) return Opcodes.D2F;
        return -1;
    }

    /**
     * {@code new Shim(a, b)} / {@code super(a, b)} where the hand-written shim lacks that constructor: spill the
     * arguments to fresh locals and call the real constructor that can use the most of them (same types, in
     * order), filling the rest with defaults. Stays inside one basic block, so stack map frames remain valid.
     */
    private static AbstractInsnNode adaptConstructor(MethodNode method, MethodInsnNode m, Hierarchy h, LinkReport report, String from) {
        Type[] args = Type.getArgumentTypes(m.desc);
        if (h.version() != null && h.version().forward() != null) {
            AbstractInsnNode viaId = IdConstructors.adapt(method, m, args, h, report, from);
            if (viaId != null) return viaId;
        }
        CtorChooser.Choice choice = CtorChooser.choose(h.find(m.owner), args, (arg, param) -> isSubtype(h, param.getInternalName(), arg.getInternalName(), 0));
        if (choice == null) {
            report.missingMember(m.owner, m.name + m.desc, from, true);
            return null;
        }
        InsnList pre = new InsnList();
        int[] slots = new int[args.length];
        int slot = method.maxLocals;
        for (int i = 0; i < args.length; i++) {
            slots[i] = slot;
            slot += args[i].getSize();
        }
        for (int i = args.length - 1; i >= 0; i--) pre.add(new VarInsnNode(args[i].getOpcode(Opcodes.ISTORE), slots[i]));
        Type[] target = Type.getArgumentTypes(choice.desc());
        int pushed = 0;
        for (int j = 0; j < target.length; j++) {
            int i = choice.map()[j];
            pre.add(i >= 0 ? new VarInsnNode(args[i].getOpcode(Opcodes.ILOAD), slots[i]) : new InsnNode(CtorChooser.defaultConst(target[j])));
            if (i >= 0 && CtorChooser.widens(args[i], target[j])) pre.add(new InsnNode(CtorChooser.widenOpcode(args[i], target[j])));
            if (i >= 0 && target[j].getSort() == Type.OBJECT && !target[j].equals(args[i])) pre.add(new TypeInsnNode(Opcodes.CHECKCAST, target[j].getInternalName()));
            pushed += target[j].getSize();
        }
        method.maxLocals = slot;
        method.maxStack += pushed;
        method.instructions.insertBefore(m, pre);
        report.stubbed(m.owner, m.name + m.desc + " -> " + choice.desc(), from);
        m.desc = choice.desc();
        return m;
    }

    // ------------------------------------------------------------------ virtual fields and reporting

    private static AbstractInsnNode virtualField(FieldInsnNode f, Hierarchy hierarchy) {
        boolean isStatic = f.getOpcode() == Opcodes.GETSTATIC || f.getOpcode() == Opcodes.PUTSTATIC;
        boolean isGet = f.getOpcode() == Opcodes.GETSTATIC || f.getOpcode() == Opcodes.GETFIELD;
        if (hierarchy.isLocal(f.owner) && hierarchy.find(f.owner).hasField(f.name, f.desc)) return null;
        Hierarchy.VirtualField vf = hierarchy.findVirtualField(f.owner, f.name, f.desc, isStatic);
        if (vf == null) return null;
        String declaring = vf.host(); // the shim class itself, or its facade for a forward version
        String self = isStatic ? "" : "L" + vf.self() + ";";
        // Read-only virtual field: the write links to the phantom field the shim declares (and is lost, as the
        // modern state it views cannot be assigned this way).
        if (!isGet && !hierarchy.find(declaring).hasMethod(ShimIndex.SETTER_PREFIX + f.name, "(" + self + f.desc + ")V")) return null;
        if (isGet) {
            return new MethodInsnNode(Opcodes.INVOKESTATIC, declaring, ShimIndex.GETTER_PREFIX + f.name, "(" + self + ")" + (vf.getterDesc() != null ? vf.getterDesc() : f.desc), false);
        }
        return new MethodInsnNode(Opcodes.INVOKESTATIC, declaring, ShimIndex.SETTER_PREFIX + f.name, "(" + self + f.desc + ")V", false);
    }

    /**
     * A library method a mod calls with a return type the installed version of the library no longer (or not yet)
     * declares ({@code IMutation.getAllele0()} returning {@code IAllele} became {@code IAlleleSpecies}): call the
     * one with the same name and arguments, narrowing the result back to the type the caller expects.
     */
    private static boolean isSubtype(Hierarchy h, String type, String target, int depth) {
        if (type.equals(target) || target.equals("java/lang/Object")) return true;
        if (depth > 12) return false;
        var info = h.find(type);
        if (info == null) return false;
        if (info.superName != null && isSubtype(h, info.superName, target, depth + 1)) return true;
        for (String i : info.interfaces) if (isSubtype(h, i, target, depth + 1)) return true;
        return false;
    }

    private static AbstractInsnNode relinkReturnType(MethodInsnNode m, Hierarchy h, LinkReport report, String from) {
        return relinkReturnType(m, h, report, from, false);
    }

    /** {@code shim}: the owner is a hand-written shim class; then the found return type must be related to the wanted one. */
    private static AbstractInsnNode relinkReturnType(MethodInsnNode m, Hierarchy h, LinkReport report, String from, boolean shim) {
        if (m.owner.startsWith("[") || h.isLocal(m.owner) || h.isSynth(m.owner)) return null;
        if (isShimNamespace(m.owner) && !shim) return null;
        if (h.resolveMethod(m.owner, m.name, m.desc) != Hierarchy.Lookup.MISSING_MEMBER) return null;
        String args = m.desc.substring(0, m.desc.indexOf(')') + 1);
        Type wanted = Type.getReturnType(m.desc);
        if (wanted.getSort() != Type.OBJECT) return null;
        String found = null;
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        todo.add(m.owner);
        while (!todo.isEmpty()) {
            String c = todo.poll();
            if (c == null || !seen.add(c)) continue;
            var info = h.find(c);
            if (info == null) continue;
            for (String key : info.methods.keySet()) {
                if (key.startsWith(m.name + args) && !key.equals(m.name + m.desc)) {
                    String ret = key.substring(m.name.length() + args.length());
                    if (ret.startsWith("L")) {
                        if (found != null && !found.equals(ret)) return null;
                        found = ret;
                    }
                }
            }
            if (info.superName != null) todo.add(info.superName);
            todo.addAll(info.interfaces);
        }
        if (found == null) return null;
        if (shim) {
            String foundName = found.substring(1, found.length() - 1);
            if (!isSubtype(h, foundName, wanted.getInternalName(), 0) && !isSubtype(h, wanted.getInternalName(), foundName, 0)) return null;
        }
        report.adapted(m.owner, m.name + m.desc + " -> " + found, from);
        m.desc = args + found;
        return new TypeInsnNode(Opcodes.CHECKCAST, wanted.getInternalName());
    }

    private static void check(Hierarchy hierarchy, LinkReport report, String from, MethodInsnNode m) {
        if (m.owner.startsWith("[")) return; // array clone() etc.
        if (hierarchy.isSynth(m.owner)) return; // demanded above
        if (isShimNamespace(m.owner) || hierarchy.isLocal(m.owner)) {
            record(report, hierarchy.resolveMethod(m.owner, m.name, m.desc), from, m.owner, m.name + m.desc, true);
        } else {
            checkLibrary(hierarchy, report, from, m.owner, m.name + m.desc, hierarchy.resolveMethod(m.owner, m.name, m.desc));
        }
    }

    private static void checkLibrary(Hierarchy hierarchy, LinkReport report, String from, String owner, String member, Hierarchy.Lookup l) {
        if (l == null) return;
        // Forge 1.6.4 and older Scala mods run on the bundled Scala 2.10 (BundledLibraries "scala210"); the class path this check reads is 2.11,
        // whose trait implementation classes ($class) and internals differ, so a scala member it lacks says nothing about the mod.
        if (owner.startsWith("scala/") && hierarchy.version() != null && hierarchy.version().numericIds()) return;
        if (l == Hierarchy.Lookup.MISSING_CLASS) {
            report.absentClass(hierarchy, owner, from);
        } else if (l == Hierarchy.Lookup.MISSING_MEMBER) {
            report.missingMember(owner, member, from, false);
        }
    }

    private static void record(LinkReport report, Hierarchy.Lookup l, String from, String owner, String member, boolean shim) {
        switch (l) {
            case MISSING_CLASS -> report.missingClass(owner, from);
            case MISSING_MEMBER -> report.missingMember(owner, member, from, shim);
            default -> { }
        }
    }

    /** True when {@code owner} and all its ancestors are classes of the jar being linked (or java.*): a member missing from it is the mod's own defect, not a shim gap. */
    private static boolean ownChain(Hierarchy h, String owner, int depth) {
        if (owner == null || depth > 40) return false;
        if (owner.startsWith("java/")) return true;
        if (!h.isLocal(owner)) return false;
        var info = h.find(owner);
        if (info == null) return false;
        if (info.superName != null && !ownChain(h, info.superName, depth + 1)) return false;
        for (String i : info.interfaces) if (!ownChain(h, i, depth + 1)) return false;
        return true;
    }

    private static boolean isVanillaSingletonHolder(String owner) {
        return isShimNamespace(owner) && (owner.endsWith("/net/minecraft/init/Blocks") || owner.endsWith("/net/minecraft/init/Items"));
    }

    private static boolean staticMismatch(MethodInsnNode m, Hierarchy h) {
        if (m.name.equals("<init>") || !h.isShim(m.owner)) return false;
        Integer access = h.resolvedMethodAccess(m.owner, m.name, m.desc);
        if (access == null) return false;
        return ((access & Opcodes.ACC_STATIC) != 0) != (m.getOpcode() == Opcodes.INVOKESTATIC);
    }

    static boolean isShimNamespace(String internalName) {
        return internalName.startsWith("legacyconnector/");
    }
}
