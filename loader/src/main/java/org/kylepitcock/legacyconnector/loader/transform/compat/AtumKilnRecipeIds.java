package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Atum 2 copies furnace recipes using only their input and output paths, dropping both namespaces. */
public final class AtumKilnRecipeIds {
    private static final String MATCHER = "org/kylepitcock/legacyconnector/compat/mods/atum/KilnIngredient";

    private AtumKilnRecipeIds() {}

    public static void apply(ClassNode node, LegacyVersion version) {
        if (version != LegacyVersion.V1_12_2 || !(node.name.equals("com/teammetallurgy/atum/api/recipe/kiln/IKilnRecipe")
                || node.name.equals("com/teammetallurgy/atum/init/AtumRecipes"))) return;
        String prefix = version.linkPrefix();
        String stack = "L" + prefix + "net/minecraft/item/ItemStack;";
        if (node.name.equals("com/teammetallurgy/atum/api/recipe/kiln/IKilnRecipe")) {
            if (node.methods.stream().anyMatch(m -> m.name.equals("isValidInput") && m.desc.equals("(" + stack + ")Z"))) {
                node.interfaces.add(MATCHER);
            }
            return;
        }
        String id = "L" + prefix + "net/minecraft/util/ResourceLocation;";
        String registry = prefix + "net/minecraftforge/registries/";
        for (var method : node.methods) {
            if (!method.name.equals("addKilnRecipes") || !method.desc.equals("()V")) continue;
            for (var insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode call) || !call.owner.equals(registry + "IForgeRegistryModifiable")
                        || !call.name.equals("containsKey") || !call.desc.equals("(" + id + ")Z")) continue;
                if (!(call.getPrevious() instanceof VarInsnNode key) || key.getOpcode() != Opcodes.ALOAD || key.var != 7
                        || !(key.getPrevious() instanceof FieldInsnNode field) || !field.name.equals("kilnRecipes")) continue;

                // The original method reads the furnace map into input (1) and output (2).
                // Keep its "already exists" branch when the earlier recipe accepts this ingredient.
                method.instructions.insertBefore(key, new InsnNode(Opcodes.DUP));
                InsnList choose = new InsnList();
                choose.add(new VarInsnNode(Opcodes.ALOAD, 1));
                choose.add(new VarInsnNode(Opcodes.ALOAD, 2));
                choose.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MATCHER, "resolve",
                        "(L" + registry + "IForgeRegistry;" + id + stack + stack + ")" + id, true));
                choose.add(new InsnNode(Opcodes.DUP));
                choose.add(new VarInsnNode(Opcodes.ASTORE, key.var));
                method.instructions.insertBefore(call, choose);
                method.maxStack = Math.max(method.maxStack, 5);
            }
        }
    }
}
