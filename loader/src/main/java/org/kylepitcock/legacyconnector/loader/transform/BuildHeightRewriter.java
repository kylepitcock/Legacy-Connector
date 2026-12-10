package org.kylepitcock.legacyconnector.loader.transform;

import java.util.HashMap;
import java.util.Map;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.kylepitcock.legacyconnector.loader.shim.ClassInfo;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * 1.7.10 worlds were 0..255 high and mod code hard-codes that range on the y coordinate it is handed: RotaryCraft's and
 * ChromatiCraft's {@code ItemBlockPlacer.checkValidBounds(stack, player, world, x, y, z)} is {@code y >= 0 && y < ...}, so their
 * machines could not be placed below y=0 of a modern overworld (-64..319). This pass makes such checks ask the world for its
 * real build range.
 *
 * <p>Rules. A method qualifies when its descriptor has a parameter that is a legacy {@code World} or {@code IBlockAccess} (or a
 * subtype) directly followed by three {@code int}s (x, y, z), and the method never stores to the world parameter's slot. The
 * middle int is {@code y}. Stores to y are accepted: javac never reuses a parameter's slot for another variable, so the local
 * stays the source's {@code y} (scans like {@code for (; y > 0; y--)} keep meaning "down to the bottom"). Then, with the y
 * load directly followed by the comparison:</p>
 * <ul>
 *   <li>{@code iload y; iflt|ifge|ifle|ifgt L} becomes {@code iload y; aload world; invokestatic BuildHeight.bottom; if_icmplt|ge|le|gt L}
 *       ({@code y < 0} is "below the bottom", {@code y > 0} "above the bottom", which is how "has a block under it" checks read);</li>
 *   <li>{@code iload y; sipush 256; if_icmp* L} becomes {@code iload y; aload world; invokestatic BuildHeight.top; if_icmp* L}, and
 *       {@code sipush 255} likewise {@code BuildHeight.lastY} (top - 1).</li>
 * </ul>
 * <p>Two more y sources: a tile entity's local derived from {@code yCoord} ({@link #tileLocals}), and the {@code double y} of an
 * instance method {@code (double x, double y, double z, ...)} of a class holding one world field (rays, {@link #doubleY}).</p>
 * <p>{@code (int)} of an entity's {@code posY} and of that ray {@code y} becomes floor (see {@link #floorPosY}).</p>
 * <p>{@code y == 0} tests and comparisons against other constants are left alone. Every rewrite keeps the stack empty at the
 * branch, so the existing stack map frames stay valid; the method's max stack grows by one. The runtime answers 0..256 for
 * generation views and dimensions that are that high, so world generation keeps 1.7.10's range (see the shim World's
 * {@code mcc$buildBottom}).</p>
 */
public final class BuildHeightRewriter {
    private static final String HELPER = "org/kylepitcock/legacyconnector/v1_7_10/bridge/BuildHeight";

    private BuildHeightRewriter() {}

    /** Number of comparisons rewritten in the class. */
    public static int apply(ClassNode node, Hierarchy hierarchy, LegacyVersion version) {
        if (version.family() == LegacyVersion.V1_12_2) {
            // 1.12.2 code takes positions as BlockPos (no int heights to widen), but (int) posY truncates there too
            int floored = 0;
            for (MethodNode m : node.methods) if (m.instructions != null) floored += floorPosY(m);
            return floored;
        }
        if (version.family() != LegacyVersion.V1_7_10) return 0;
        String world = version.linkPrefix() + "net/minecraft/world/World";
        String access = version.linkPrefix() + "net/minecraft/world/IBlockAccess";
        String entity = version.linkPrefix() + "net/minecraft/entity/Entity";
        String helperArg = "(L" + access + ";)I";
        Map<String, Boolean> worldLike = new HashMap<>();
        String worldField = null;
        int rewritten = 0;
        for (MethodNode m : node.methods) {
            if (m.instructions == null || m.instructions.size() == 0) continue;
            rewritten += floorPosY(m);
            rewritten += voidPosY(m, entity);
            // IGuiHandler's (id, player, world, x, y, z): y is a marker there, not a height (Railcraft's entity GUIs pass x = entity id, y = -1)
            if (m.name.equals("getServerGuiElement") || m.name.equals("getClientGuiElement")) continue;
            int[] slots = slots(m, t -> worldLike.computeIfAbsent(t, n -> isWorldLike(n, world, access, hierarchy, 0)));
            if (slots == null) {
                int[] dSlots = doubleSlots(m, t -> worldLike.computeIfAbsent(t, n -> isWorldLike(n, world, access, hierarchy, 0)));
                if (dSlots != null && !storesTo(m, dSlots[0])) {
                    rewritten += worldDoubleY(m, dSlots[0], dSlots[1], helperArg);
                }
                rewritten += tileLocals(m, world, helperArg);
                if (worldField == null) worldField = worldField(node, t -> worldLike.computeIfAbsent(t, n -> isWorldLike(n, world, access, hierarchy, 0)));
                if (!worldField.isEmpty()) rewritten += doubleY(node, m, worldField, helperArg);
                continue;
            }
            int worldSlot = slots[0], ySlot = slots[1];
            if (storesTo(m, worldSlot)) continue;
            int n = 0;
            InsnList insns = m.instructions;
            for (AbstractInsnNode insn = insns.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn.getOpcode() != Opcodes.ILOAD || ((VarInsnNode) insn).var != ySlot) continue;
                AbstractInsnNode next = insn.getNext();
                if (next == null) break;
                int op = next.getOpcode();
                if (op == Opcodes.IFLT || op == Opcodes.IFGE || op == Opcodes.IFLE || op == Opcodes.IFGT) {
                    JumpInsnNode jump = (JumpInsnNode) next;
                    insns.insert(insn, helper(worldSlot, "bottom", helperArg));
                    jump.setOpcode(op - Opcodes.IFLT + Opcodes.IF_ICMPLT);
                    insn = jump;
                    n++;
                } else if (op == Opcodes.SIPUSH && (((IntInsnNode) next).operand == 256 || ((IntInsnNode) next).operand == 255)
                        && next.getNext() != null && next.getNext().getOpcode() >= Opcodes.IF_ICMPEQ && next.getNext().getOpcode() <= Opcodes.IF_ICMPLE) {
                    String name = ((IntInsnNode) next).operand == 256 ? "top" : "lastY";
                    AbstractInsnNode jump = next.getNext();
                    insns.insert(insn, helper(worldSlot, name, helperArg));
                    insns.remove(next);
                    insn = jump;
                    n++;
                }
            }
            if (n > 0) {
                m.maxStack += 1;
                rewritten += n;
            }
        }
        return rewritten;
    }

    /**
     * Tile entity methods that scan from their own {@code yCoord} with a local ({@code int y = yCoord - 1; ... y >= 0}; BuildCraft's
     * mining well and quarry): a local int whose every store is {@code this.yCoord} plus or minus constants (or itself) is a y
     * coordinate, and its zero tests ask the tile's {@code worldObj} for the bottom of the build range instead.
     */
    private static int tileLocals(MethodNode m, String world, String helperArg) {
        if ((m.access & Opcodes.ACC_STATIC) != 0) return 0;
        int paramSlots = Type.getArgumentsAndReturnSizes(m.desc) >> 2;
        java.util.Map<Integer, String> owners = new HashMap<>();
        java.util.Set<Integer> bad = new java.util.HashSet<>();
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() != Opcodes.ISTORE) continue;
            int slot = ((VarInsnNode) insn).var;
            if (slot < paramSlots) { bad.add(slot); continue; }
            String owner = null;
            boolean ok = false;
            for (AbstractInsnNode p = insn.getPrevious(); p != null; p = p.getPrevious()) {
                int op = p.getOpcode();
                if (op == -1) continue;
                if (op == Opcodes.GETFIELD) {
                    FieldInsnNode f = (FieldInsnNode) p;
                    if (f.name.equals("yCoord") && f.desc.equals("I")) {
                        AbstractInsnNode q = p.getPrevious();
                        ok = q != null && q.getOpcode() == Opcodes.ALOAD && ((VarInsnNode) q).var == 0;
                        owner = f.owner;
                    }
                    break;
                }
                if (op == Opcodes.ILOAD && ((VarInsnNode) p).var == slot) { ok = true; break; } // y = y +- constants
                if (!( (op >= Opcodes.ICONST_M1 && op <= Opcodes.ICONST_5) || op == Opcodes.BIPUSH || op == Opcodes.SIPUSH
                        || op == Opcodes.IADD || op == Opcodes.ISUB)) break;
            }
            if (!ok) bad.add(slot);
            else if (owner != null) owners.putIfAbsent(slot, owner);
        }
        int n = 0;
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() != Opcodes.ILOAD) continue;
            int slot = ((VarInsnNode) insn).var;
            if (bad.contains(slot) || !owners.containsKey(slot)) continue;
            AbstractInsnNode next = insn.getNext();
            if (next == null) break;
            int op = next.getOpcode();
            if (op == Opcodes.IFLT || op == Opcodes.IFGE || op == Opcodes.IFLE || op == Opcodes.IFGT) {
                JumpInsnNode jump = (JumpInsnNode) next;
                InsnList l = new InsnList();
                l.add(new VarInsnNode(Opcodes.ALOAD, 0));
                l.add(new FieldInsnNode(Opcodes.GETFIELD, owners.get(slot), "worldObj", "L" + world + ";"));
                l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "bottom", helperArg, false));
                m.instructions.insert(insn, l);
                jump.setOpcode(op - Opcodes.IFLT + Opcodes.IF_ICMPLT);
                insn = jump;
                n++;
            }
        }
        if (n > 0) m.maxStack += 1;
        return n;
    }

    /** The descriptor of the class's only world field (declared in the class itself, not static), or "" when it has none or several. */
    private static String worldField(ClassNode node, java.util.function.Predicate<String> isWorld) {
        String found = "";
        for (var f : node.fields) {
            if ((f.access & Opcodes.ACC_STATIC) != 0 || !f.desc.startsWith("L") || !isWorld.test(f.desc.substring(1, f.desc.length() - 1))) continue;
            if (!found.isEmpty()) return "";
            found = f.name + " " + f.desc;
        }
        return found;
    }

    /**
     * Ray and scan methods of an object holding a world ({@code this.worldObj}) that start from {@code (double x, double y, double z)}:
     * IC2's {@code ExplosionIC2.shootRay} steps along a ray {@code while (y > 0.0 && y < mapHeight)}, so an explosion below y=0 of a
     * modern world (deepslate, superflat) stopped every ray at once and broke nothing. A zero test of that y
     * ({@code dload y; dconst_0; dcmpl|dcmpg; if*}) compares with the bottom of the build range of the object's world instead.
     */
    private static int doubleY(ClassNode node, MethodNode m, String worldField, String helperArg) {
        if ((m.access & Opcodes.ACC_STATIC) != 0) return 0;
        Type[] args = Type.getArgumentTypes(m.desc);
        if (args.length < 3 || args[0] != Type.DOUBLE_TYPE || args[1] != Type.DOUBLE_TYPE || args[2] != Type.DOUBLE_TYPE) return 0;
        int ySlot = 3; // this, x (2 slots), y
        String[] field = worldField.split(" ");
        int n = 0;
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() != Opcodes.DLOAD || ((VarInsnNode) insn).var != ySlot) continue;
            AbstractInsnNode zero = insn.getNext();
            if (zero == null || zero.getOpcode() != Opcodes.DCONST_0) continue;
            AbstractInsnNode cmp = zero.getNext();
            if (cmp == null || (cmp.getOpcode() != Opcodes.DCMPL && cmp.getOpcode() != Opcodes.DCMPG)) continue;
            AbstractInsnNode jump = cmp.getNext();
            if (jump == null || jump.getOpcode() < Opcodes.IFEQ || jump.getOpcode() > Opcodes.IFLE
                    || jump.getOpcode() == Opcodes.IFEQ || jump.getOpcode() == Opcodes.IFNE) continue;
            InsnList l = new InsnList();
            l.add(new VarInsnNode(Opcodes.ALOAD, 0));
            l.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, field[0], field[1]));
            l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "bottom", helperArg, false));
            l.add(new org.objectweb.asm.tree.InsnNode(Opcodes.I2D));
            m.instructions.insert(insn, l);
            m.instructions.remove(zero);
            insn = jump;
            n++;
        }
        if (n > 0) m.maxStack += 2;
        // the same ray reads its blocks at (int) y, which truncates towards zero: below y=0 that is the block above
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() != Opcodes.DLOAD || ((VarInsnNode) insn).var != ySlot) continue;
            if (insn.getNext() != null && insn.getNext().getOpcode() == Opcodes.D2I) {
                insn = floor(m, insn.getNext());
                n++;
            }
        }
        return n;
    }

    /**
     * {@code (int) posY} (also {@code (int) (posY + 0.5)}) is the block an entity is in only while y is not negative, which
     * 1.7.10 guaranteed: IC2's dynamite centres its 3x3x3 blast on it, so below y=0 it missed the floor. Floor gives the same
     * result for every y a 1.7.10 world had.
     */
    private static int floorPosY(MethodNode m) {
        int n = 0;
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (!readsEntityY(insn)) continue;
            AbstractInsnNode next = insn.getNext();
            if (next != null && (next.getOpcode() == Opcodes.LDC || next.getOpcode() == Opcodes.DCONST_1) && next.getNext() != null
                    && (next.getNext().getOpcode() == Opcodes.DADD || next.getNext().getOpcode() == Opcodes.DSUB)) {
                next = next.getNext().getNext();
            }
            if (next != null && next.getOpcode() == Opcodes.D2I) {
                insn = floor(m, next);
                n++;
            }
        }
        return n;
    }

    /**
     * Shifts negative {@code Entity.posY} void-threshold checks (e.g. {@code this.posY > -10.0D}) by the world's real
     * build bottom so projectiles and entities remain valid below {@code y = 0} in modern worlds.
     */
    private static int voidPosY(MethodNode m, String entityInternalName) {
        int n = 0;
        InsnList insns = m.instructions;
        String desc = "(L" + entityInternalName + ";D)D";
        for (AbstractInsnNode insn = insns.getFirst(); insn != null; insn = insn.getNext()) {
            if (!readsEntityY(insn)) continue;
            if (!(insn.getPrevious() instanceof VarInsnNode prev) || prev.getOpcode() != Opcodes.ALOAD) continue;
            if (!(insn.getNext() instanceof LdcInsnNode ldc) || !(ldc.cst instanceof Double d)) continue;
            if (d >= 0.0D || d < -64.0D) continue;
            AbstractInsnNode cmp = ldc.getNext();
            if (cmp == null || (cmp.getOpcode() != Opcodes.DCMPL && cmp.getOpcode() != Opcodes.DCMPG)) continue;
            AbstractInsnNode jump = cmp.getNext();
            if (jump == null || (jump.getOpcode() != Opcodes.IFLT && jump.getOpcode() != Opcodes.IFLE
                    && jump.getOpcode() != Opcodes.IFGT && jump.getOpcode() != Opcodes.IFGE)) continue;

            InsnList replacement = new InsnList();
            replacement.add(new VarInsnNode(Opcodes.ALOAD, prev.var));
            replacement.add(new LdcInsnNode(d));
            MethodInsnNode call = new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "shiftBottom", desc, false);
            replacement.add(call);
            insns.insert(ldc, replacement);
            insns.remove(ldc);
            insn = jump;
            n++;
        }
        if (n > 0) m.maxStack += 1;
        return n;
    }

    /** A read of an entity's height: the field, or (once the linker made it a virtual field) its {@code mcc$get$} accessor. */
    private static boolean readsEntityY(AbstractInsnNode insn) {
        String name;
        if (insn instanceof FieldInsnNode f && f.getOpcode() == Opcodes.GETFIELD && f.desc.equals("D")) name = f.name;
        else if (insn instanceof MethodInsnNode c && c.getOpcode() == Opcodes.INVOKESTATIC && c.name.startsWith("mcc$get$") && c.desc.endsWith(")D")) {
            name = c.name.substring("mcc$get$".length());
        } else return false;
        return name.equals("posY") || name.equals("prevPosY") || name.equals("lastTickPosY");
    }

    private static AbstractInsnNode floor(MethodNode m, AbstractInsnNode d2i) {
        MethodInsnNode call = new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "floor", "(D)I", false);
        m.instructions.set(d2i, call);
        return call;
    }

    private static InsnList helper(int worldSlot, String name, String desc) {
        InsnList l = new InsnList();
        l.add(new VarInsnNode(Opcodes.ALOAD, worldSlot));
        l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, name, desc, false));
        return l;
    }

    /** {world slot, y slot} of the first (world, double, double, double) run of parameters, or null. */
    private static int[] doubleSlots(MethodNode m, java.util.function.Predicate<String> isWorld) {
        Type[] args = Type.getArgumentTypes(m.desc);
        int slot = (m.access & Opcodes.ACC_STATIC) != 0 ? 0 : 1;
        for (int i = 0; i < args.length; i++) {
            if (i + 3 < args.length && args[i].getSort() == Type.OBJECT && args[i + 1] == Type.DOUBLE_TYPE
                    && args[i + 2] == Type.DOUBLE_TYPE && args[i + 3] == Type.DOUBLE_TYPE
                    && isWorld.test(args[i].getInternalName())) {
                return new int[] {slot, slot + 3};
            }
            slot += args[i].getSize();
        }
        return null;
    }

    /**
     * Handles {@code (World, double x, double y, double z, ...)} helpers that truncate {@code y} (or {@code y + 0.5})
     * into an {@code int} local and then test {@code yi < 0} / {@code yi > 255} or {@code (yi +- offset) < 0} / {@code > 255}.
     */
    private static int worldDoubleY(MethodNode m, int worldSlot, int doubleYSlot, String helperArg) {
        int n = 0;
        java.util.Set<Integer> yIntSlots = new java.util.HashSet<>();
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() != Opcodes.DLOAD || ((VarInsnNode) insn).var != doubleYSlot) continue;
            AbstractInsnNode after = insn.getNext();
            if (after != null && (after.getOpcode() == Opcodes.LDC || after.getOpcode() == Opcodes.DCONST_1)
                    && after.getNext() != null && (after.getNext().getOpcode() == Opcodes.DADD || after.getNext().getOpcode() == Opcodes.DSUB)) {
                after = after.getNext().getNext();
            }
            if (after != null && after.getOpcode() == Opcodes.D2I) {
                AbstractInsnNode floored = floor(m, after);
                n++;
                if (floored.getNext() != null && floored.getNext().getOpcode() == Opcodes.ISTORE) {
                    yIntSlots.add(((VarInsnNode) floored.getNext()).var);
                }
                insn = floored;
            }
        }
        if (yIntSlots.isEmpty()) return n;
        int boundsRewritten = 0;
        InsnList insns = m.instructions;
        for (AbstractInsnNode insn = insns.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() != Opcodes.ILOAD || !yIntSlots.contains(((VarInsnNode) insn).var)) continue;
            AbstractInsnNode valueEnd = insn;
            AbstractInsnNode next = insn.getNext();
            if (next != null && next.getOpcode() == Opcodes.ILOAD && next.getNext() != null
                    && (next.getNext().getOpcode() == Opcodes.IADD || next.getNext().getOpcode() == Opcodes.ISUB)) {
                valueEnd = next.getNext();
                next = valueEnd.getNext();
            }
            if (next == null) break;
            int op = next.getOpcode();
            if (op == Opcodes.IFLT || op == Opcodes.IFGE || op == Opcodes.IFLE || op == Opcodes.IFGT) {
                JumpInsnNode jump = (JumpInsnNode) next;
                insns.insert(valueEnd, helper(worldSlot, "bottom", helperArg));
                jump.setOpcode(op - Opcodes.IFLT + Opcodes.IF_ICMPLT);
                insn = jump;
                boundsRewritten++;
            } else if (op == Opcodes.SIPUSH && (((IntInsnNode) next).operand == 256 || ((IntInsnNode) next).operand == 255)
                    && next.getNext() != null && next.getNext().getOpcode() >= Opcodes.IF_ICMPEQ && next.getNext().getOpcode() <= Opcodes.IF_ICMPLE) {
                String name = ((IntInsnNode) next).operand == 256 ? "top" : "lastY";
                AbstractInsnNode jump = next.getNext();
                insns.insert(valueEnd, helper(worldSlot, name, helperArg));
                insns.remove(next);
                insn = jump;
                boundsRewritten++;
            }
        }
        if (boundsRewritten > 0) m.maxStack += 1;
        return n + boundsRewritten;
    }

    /** {world slot, y slot} of the first (world, int, int, int) run of parameters, or null. */
    private static int[] slots(MethodNode m, java.util.function.Predicate<String> isWorld) {
        Type[] args = Type.getArgumentTypes(m.desc);
        int slot = (m.access & Opcodes.ACC_STATIC) != 0 ? 0 : 1;
        for (int i = 0; i < args.length; i++) {
            if (i + 3 < args.length && args[i].getSort() == Type.OBJECT && args[i + 1] == Type.INT_TYPE && args[i + 2] == Type.INT_TYPE
                    && args[i + 3] == Type.INT_TYPE && isWorld.test(args[i].getInternalName())) {
                return new int[] {slot, slot + 2};
            }
            slot += args[i].getSize();
        }
        return null;
    }

    private static boolean storesTo(MethodNode m, int slot) {
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == Opcodes.ASTORE && ((VarInsnNode) insn).var == slot) return true;
        }
        return false;
    }

    private static boolean isWorldLike(String name, String world, String access, Hierarchy hierarchy, int depth) {
        if (name == null || depth > 32) return false;
        if (name.equals(world) || name.equals(access)) return true;
        if (name.startsWith("java/")) return false;
        ClassInfo info = hierarchy.find(name);
        if (info == null) return false;
        if (isWorldLike(info.superName, world, access, hierarchy, depth + 1)) return true;
        for (String i : info.interfaces) if (isWorldLike(i, world, access, hierarchy, depth + 1)) return true;
        return false;
    }
}
