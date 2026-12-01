package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Class names in string constants (Class.forName of reflection-only mods) follow the class renames (#366). */
class Forge1201ClassNameStringsTest {

    @Test
    void renamedClassNamesInStringsFollowTheRenames() {
        Map<String, String> renames = Map.of(
                "net/minecraftforge/registries/ForgeRegistries", "legacyconnector/v1_20_1/net/minecraftforge/registries/ForgeRegistries",
                "top/theillusivec4/curios/api/client/ICurioRenderer$HumanoidRender", "org/kylepitcock/legacyconnector/v1_20_1/migrate/CuriosHumanoidRender");
        ClassNode node = new ClassNode();
        MethodNode m = new MethodNode(Opcodes.ACC_STATIC, "f", "()V", null, null);
        LdcInsnNode registries = new LdcInsnNode("net.minecraftforge.registries.ForgeRegistries");
        LdcInsnNode inner = new LdcInsnNode("top.theillusivec4.curios.api.client.ICurioRenderer$HumanoidRender");
        LdcInsnNode same = new LdcInsnNode("net.minecraft.world.item.Item");
        LdcInsnNode text = new LdcInsnNode("textures/misc/forgotten_hat_worn.png");
        LdcInsnNode lower = new LdcInsnNode("forge.block_reach");
        m.instructions.add(registries);
        m.instructions.add(inner);
        m.instructions.add(same);
        m.instructions.add(text);
        m.instructions.add(lower);
        m.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(m);

        int n = Forge1201Transformer.mapClassNameStrings(node, name -> renames.getOrDefault(name, name));

        assertEquals(2, n);
        assertEquals("legacyconnector.v1_20_1.net.minecraftforge.registries.ForgeRegistries", registries.cst);
        assertEquals("org.kylepitcock.legacyconnector.v1_20_1.migrate.CuriosHumanoidRender", inner.cst);
        assertEquals("net.minecraft.world.item.Item", same.cst);
        assertEquals("textures/misc/forgotten_hat_worn.png", text.cst);
        assertEquals("forge.block_reach", lower.cst);
    }
}
