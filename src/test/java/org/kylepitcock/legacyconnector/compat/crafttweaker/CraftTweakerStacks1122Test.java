package org.kylepitcock.legacyconnector.compat.crafttweaker;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.crafttweaker.api.minecraft.CraftTweakerMC;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CraftTweakerStacks1122Test {
    @BeforeAll
    static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void modifyingAConvertedToolPreservesItsOtherNativeComponents() {
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        tool.setDamageValue(17);
        var name = Component.literal("Drill").withStyle(ChatFormatting.GOLD);
        tool.set(DataComponents.CUSTOM_NAME, name);
        tool.set(DataComponents.CUSTOM_MODEL_DATA, new net.minecraft.world.item.component.CustomModelData(42));

        var legacy = CraftTweakerMC.fromModern(tool);
        assertEquals("Drill", legacy.getDisplayName());
        CraftTweakerMC.getItemStack(legacy).setItemDamage(6);
        assertEquals(17, legacy.getDamage());
        ItemStack changed = CraftTweakerMC.toModern(legacy.withDamage(24));
        assertEquals(24, changed.getDamageValue());
        assertEquals(name, changed.get(DataComponents.CUSTOM_NAME));
        assertEquals(tool.get(DataComponents.CUSTOM_MODEL_DATA), changed.get(DataComponents.CUSTOM_MODEL_DATA));
        assertEquals(17, tool.getDamageValue());
    }
}
