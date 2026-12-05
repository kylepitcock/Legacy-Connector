package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;

/** Give the inspected Dimensional Doors schematic method live chunk-section views. */
public final class DimDoorsSchematicSections1122 {
    private static final String PREFIX = "legacyconnector/v1_12_2/";
    private static final String CHUNK = PREFIX + "net/minecraft/world/chunk/Chunk";
    private static final String SECTION = PREFIX + "net/minecraft/world/chunk/storage/ExtendedBlockStorage";
    private static final String VIEWS = "org/kylepitcock/legacyconnector/compat/mods/dimdoors/SchematicSections";

    private DimDoorsSchematicSections1122() {}

    /** The inspected jar declares 3.2.2 in @Mod and 3.2.3 in mcmod.info. */
    public static boolean eligible(LegacyJar jar) {
        return jar.version == LegacyVersion.V1_12_2 && jar.mods.stream()
                .anyMatch(mod -> "dimdoors".equals(mod.legacyId) && "3.2.2".equals(mod.version));
    }

    public static boolean apply(ClassNode node) {
        if (!"org/dimdev/ddutils/schem/Schematic".equals(node.name)) return false;
        for (var method : node.methods) {
            if (!"setBlocks".equals(method.name) || !method.desc.equals("(L" + PREFIX + "net/minecraft/world/World;III)V")) continue;
            MethodInsnNode target = null;
            boolean createsSection = false, writesSection = false, arrayStore = false;
            for (var insn : method.instructions) {
                if (insn.getOpcode() == Opcodes.AASTORE) arrayStore = true;
                if (insn instanceof TypeInsnNode type && type.getOpcode() == Opcodes.NEW && type.desc.equals(SECTION)) createsSection = true;
                if (!(insn instanceof MethodInsnNode call)) continue;
                if (call.owner.equals(SECTION) && call.name.equals("set") && call.desc.equals("(IIIL" + PREFIX + "net/minecraft/block/state/IBlockState;)V")) writesSection = true;
                if (call.getOpcode() != Opcodes.INVOKEVIRTUAL || !call.owner.equals(CHUNK) || !call.name.equals("getBlockStorageArray")
                        || !call.desc.equals("()[L" + SECTION + ";")) continue;
                if (target != null) return false;
                target = call;
            }
            if (target == null || !createsSection || !writesSection || !arrayStore) return false;
            target.setOpcode(Opcodes.INVOKESTATIC);
            target.owner = VIEWS;
            target.name = "forChunk";
            target.desc = "(L" + CHUNK + ";)[L" + SECTION + ";";
            target.itf = false;
            return true;
        }
        return false;
    }
}
