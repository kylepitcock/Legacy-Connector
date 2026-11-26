package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.kylepitcock.legacyconnector.loader.LibraryBridges;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Keep 1.12 script discovery separate from native scripts and use the translated LaunchWrapper environment. */
public final class CraftTweakerSidecar1122 {
    private CraftTweakerSidecar1122() {}

    public static boolean hasNativeCompiler() {
        return LibraryBridges.seenModernIds().contains("crafttweaker");
    }

    public static void apply(ClassNode node) {
        if (node.name.equals("youyihj/zenutils/Reference")) {
            // ZenUtils 1.27 infers Cleanroom solely from Java > 8. Here its actual loader is NeoForge with a
            // LaunchWrapper facade. Selecting its normal Forge path keeps the original class-byte lookups.
            for (var method : node.methods) if (method.name.equals("<clinit>")) {
                for (var insn : method.instructions) {
                    if (insn instanceof FieldInsnNode field && field.getOpcode() == Opcodes.PUTSTATIC
                            && field.owner.equals(node.name) && field.name.equals("IS_CLEANROOM") && field.desc.equals("Z")) {
                        method.instructions.insertBefore(field, new InsnNode(Opcodes.POP));
                        method.instructions.insertBefore(field, new InsnNode(Opcodes.ICONST_0));
                    }
                }
            }
        }
        if (node.name.equals("youyihj/zenutils/impl/util/InternalUtils")) {
            // Its direct jar scan must see the classes supplied to the JVM, including relocated descriptors and
            // stripped @Optional members. The original fetcher's LaunchWrapper/reflection fallback still runs.
            for (var method : node.methods) {
                for (var insn : method.instructions) {
                    if (insn instanceof MethodInsnNode call && call.owner.equals("java/util/Collections")
                            && call.name.equals("singletonList") && call.getPrevious() instanceof MethodInsnNode paths
                            && paths.owner.equals("java/nio/file/Paths") && paths.name.equals("get")) {
                        call.owner = "org/kylepitcock/legacyconnector/v1_12_2/bridge/LegacyClasspath1122";
                        call.name = "translatedSources";
                        call.desc = "(Ljava/nio/file/Path;)Ljava/util/List;";
                    }
                }
            }
        }
        if (node.name.equals("crafttweaker/mc1120/CraftTweaker")) {
            softenZenRegisterDiscovery(node);
        }
        if (node.name.equals("youyihj/zenutils/ZenUtils")) {
            softenSidedZenRegisterDiscovery(node);
        }
        if (!hasNativeCompiler()) return;
        if (node.name.equals("crafttweaker/mc1120/brackets/BracketHandlerItem")) {
            for (var method : node.methods) {
                if (!method.name.equals("rebuildItemRegistry") || !method.desc.equals("()V")) continue;
                for (var insn : method.instructions) {
                    if (insn instanceof MethodInsnNode call && call.owner.equals("crafttweaker/mc1120/item/MCItemUtils")
                            && call.name.equals("createItemList") && call.desc.equals("()V")) {
                        method.instructions.insertBefore(call, new FieldInsnNode(Opcodes.GETSTATIC, node.name, "itemNames", "Ljava/util/Map;"));
                        method.instructions.insertBefore(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "org/kylepitcock/legacyconnector/compat/crafttweaker/NativeBrackets1122", "addHostItems", "(Ljava/util/Map;)V", false));
                    }
                }
            }
        }
        if (node.name.equals("crafttweaker/mc1120/commands/CTChatCommand")) {
            for (var method : node.methods) {
                for (var insn : method.instructions) {
                    if (!(insn instanceof LdcInsnNode literal)) continue;
                    if (method.name.equals("getName") && method.desc.equals("()Ljava/lang/String;") && "crafttweaker".equals(literal.cst)) literal.cst = "crafttweaker4";
                    if (method.name.equals("<clinit>") && "ct".equals(literal.cst)) literal.cst = "ct4";
                }
            }
        }
        if (!node.name.equals("crafttweaker/mc1120/CraftTweaker") && !node.name.equals("crafttweaker/mc1120/commands/Commands$26")
                && !node.name.equals("youyihj/zenutils/impl/runtime/ZenUtilsTweaker")) return;
        for (var method : node.methods) {
            for (var insn : method.instructions) {
                if (insn instanceof LdcInsnNode literal && ("scripts".equals(literal.cst) || "scripts/".equals(literal.cst))
                        && literal.getNext() instanceof MethodInsnNode call && call.owner.equals("java/io/File")
                        && call.name.equals("<init>") && call.desc.equals("(Ljava/lang/String;)V")) {
                    literal.cst = "legacy-scripts/1.12.2";
                }
            }
        }
    }

    /**
     * CraftTweaker's {@code @ZenRegister} discovery loads each API class and calls
     * {@code CraftTweakerAPI.registerClass}. Some registered classes expose methods whose signatures
     * mention optional mods, or a legacy binding that the host cannot provide. Keep those failures
     * scoped to the one class so they do not abort discovery of later APIs. No registration is faked:
     * the unsupported class is logged and skipped.
     */
    private static void softenZenRegisterDiscovery(ClassNode node) {
        for (var method : node.methods) {
            if (!method.name.equals("lambda$onPreInitialization$2")
                    || !method.desc.endsWith("ASMDataTable$ASMData;)V")) continue;
            for (var handler : method.tryCatchBlocks) {
                if (!"java/lang/ClassNotFoundException".equals(handler.type)) continue;
                boolean alreadyCovered = method.tryCatchBlocks.stream().anyMatch(candidate ->
                        "java/lang/LinkageError".equals(candidate.type)
                                && candidate.start == handler.start && candidate.end == handler.end
                                && candidate.handler == handler.handler);
                if (!alreadyCovered) method.tryCatchBlocks.add(new org.objectweb.asm.tree.TryCatchBlockNode(
                        handler.start, handler.end, handler.handler, "java/lang/LinkageError"));
                addCatchType(method, handler, "java/lang/UnsupportedOperationException");
                softenDiscoveryLog(method,
                        "CraftTweaker skipped an API class after a discovery or binding failure");
                return;
            }
        }
    }

    private static void softenSidedZenRegisterDiscovery(ClassNode node) {
        for (var method : node.methods) {
            if (!method.name.equals("lambda$readSidedZenRegisters$1")
                    || !method.desc.endsWith("ASMDataTable$ASMData;)V")) continue;
            for (var handler : method.tryCatchBlocks) {
                if (!"java/lang/ClassNotFoundException".equals(handler.type)) continue;
                addCatchType(method, handler, "java/lang/UnsupportedOperationException");
                softenDiscoveryLog(method,
                        "ZenUtils skipped a sided API class after a discovery or binding failure");
                return;
            }
        }
    }

    private static void addCatchType(org.objectweb.asm.tree.MethodNode method,
            org.objectweb.asm.tree.TryCatchBlockNode handler, String type) {
        boolean alreadyCovered = method.tryCatchBlocks.stream().anyMatch(candidate ->
                type.equals(candidate.type) && candidate.start == handler.start && candidate.end == handler.end
                        && candidate.handler == handler.handler);
        if (!alreadyCovered) method.tryCatchBlocks.add(new org.objectweb.asm.tree.TryCatchBlockNode(
                handler.start, handler.end, handler.handler, type));
    }

    private static void softenDiscoveryLog(org.objectweb.asm.tree.MethodNode method, String message) {
        for (var instruction : method.instructions) {
            if (!(instruction instanceof MethodInsnNode call)
                    || !call.owner.equals("org/apache/logging/log4j/Logger")
                    || !call.name.equals("catching") || !call.desc.equals("(Ljava/lang/Throwable;)V")) continue;
            var throwable = call.getPrevious();
            var logger = throwable == null ? null : throwable.getPrevious();
            if (!(throwable instanceof org.objectweb.asm.tree.VarInsnNode load)
                    || load.getOpcode() != Opcodes.ALOAD
                    || !(logger instanceof FieldInsnNode field)
                    || field.getOpcode() != Opcodes.GETSTATIC) return;
            method.instructions.insert(field, new LdcInsnNode(message));
            call.name = "warn";
            call.desc = "(Ljava/lang/Object;Ljava/lang/Throwable;)V";
            return;
        }
    }
}
