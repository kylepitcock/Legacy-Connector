package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.VarInsnNode;

/** Give the inspected Dimensional Doors schematic method live chunk-section views. */
public final class DimDoorsSchematicSections1122 {
    private static final String PREFIX = "legacyconnector/v1_12_2/";
    private static final String CHUNK = PREFIX + "net/minecraft/world/chunk/Chunk";
    private static final String SECTION = PREFIX + "net/minecraft/world/chunk/storage/ExtendedBlockStorage";
    private static final String VIEWS = "org/kylepitcock/legacyconnector/compat/mods/dimdoors/SchematicSections";

    private DimDoorsSchematicSections1122() {}

    /** The inspected jar declares 3.2.2 in @Mod and 3.2.3 in mcmod.info. */
    public static boolean eligible(LegacyJar jar) {
        if (jar.version != LegacyVersion.V1_12_2 || jar.mods.stream()
                .noneMatch(mod -> "dimdoors".equals(mod.legacyId) && "3.2.2".equals(mod.version))) return false;
        try (var zip = new java.util.zip.ZipFile(jar.existing().toFile())) {
            var entry = zip.getEntry("org/dimdev/ddutils/schem/Schematic.class");
            if (entry == null) return false;
            try (var stream = zip.getInputStream(entry)) {
                byte[] hash = java.security.MessageDigest.getInstance("SHA-256").digest(stream.readAllBytes());
                return java.util.HexFormat.of().formatHex(hash)
                        .equals("838aaad3513a5381f428cdd425ddf5296b04f04a5463093c58a994d3354c1d8d");
            }
        } catch (java.io.IOException | java.security.NoSuchAlgorithmException e) {
            return false;
        }
    }

    public static boolean apply(ClassNode node) {
        if (!"org/dimdev/ddutils/schem/Schematic".equals(node.name)) return false;
        String world = "L" + PREFIX + "net/minecraft/world/World;";
        var place = node.methods.stream().filter(m -> m.name.equals("place") && m.desc.equals("(" + world + "III)V"))
                .findFirst().orElse(null);
        if (place == null) return false;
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
            InsnList preflight = new InsnList();
            preflight.add(new VarInsnNode(Opcodes.ALOAD, 1));
            for (int i = 2; i <= 4; i++) preflight.add(new VarInsnNode(Opcodes.ILOAD, i));
            for (String field : new String[] {"width", "height", "length"}) {
                preflight.add(new VarInsnNode(Opcodes.ALOAD, 0));
                preflight.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, field, "S"));
            }
            preflight.add(new MethodInsnNode(Opcodes.INVOKESTATIC, VIEWS, "preflight", "(" + world + "IIIIII)V", false));
            place.instructions.insert(preflight);
            place.maxStack = Math.max(place.maxStack, 7);
            return true;
        }
        return false;
    }
}
