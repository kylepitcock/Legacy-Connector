package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.init.Blocks;
import legacyconnector.v1_12_2.net.minecraft.init.Items;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemSeedFood;
import legacyconnector.v1_12_2.net.minecraft.item.ItemSeeds;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraftforge.common.EnumPlantType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class VanillaSeedItemTypes1122Test {
    @BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true); dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
    }

    private static void seed(Item item, Block crop, Block soil, EnumPlantType plantType, net.minecraft.world.item.Item modern) {
        var seed = assertInstanceOf(ItemSeeds.class, item);
        assertSame(crop, seed.getPlant(null, null).getBlock());
        assertSame(soil, seed.mcc$soil());
        assertEquals(plantType, seed.getPlantType(null, null));
        assertSame(item, Vanilla1122.itemForModern(modern));
        assertSame(modern, Stacks1122.toModern(new ItemStack(item)).getItem());
        assertSame(item, Stacks1122.fromModern(new net.minecraft.world.item.ItemStack(modern)).getItem());
    }

    private static void food(Item item, Block crop, int nutrition, float saturation, net.minecraft.world.item.Item modern) {
        var food = assertInstanceOf(ItemSeedFood.class, item);
        assertSame(crop, food.getPlant(null, null).getBlock());
        assertSame(Blocks.FARMLAND, food.mcc$soil());
        assertEquals(EnumPlantType.Crop, food.getPlantType(null, null));
        assertEquals(nutrition, food.getHealAmount(new ItemStack(item)));
        assertEquals(saturation, food.getSaturationModifier(new ItemStack(item)), 0.00001F);
        assertSame(item, Vanilla1122.itemForModern(modern));
        assertSame(modern, Stacks1122.toModern(new ItemStack(item)).getItem());
        assertSame(item, Stacks1122.fromModern(new net.minecraft.world.item.ItemStack(modern)).getItem());
    }

    @Test void jerVanillaCropCastsAndCropDataMatchForge112() {
        food(Items.POTATO, Blocks.POTATOES, 1, 0.3F, net.minecraft.world.item.Items.POTATO);
        food(Items.CARROT, Blocks.CARROTS, 3, 0.6F, net.minecraft.world.item.Items.CARROT);
        seed(Items.WHEAT_SEEDS, Blocks.WHEAT, Blocks.FARMLAND, EnumPlantType.Crop, net.minecraft.world.item.Items.WHEAT_SEEDS);
        seed(Items.PUMPKIN_SEEDS, Blocks.PUMPKIN_STEM, Blocks.FARMLAND, EnumPlantType.Crop, net.minecraft.world.item.Items.PUMPKIN_SEEDS);
        seed(Items.MELON_SEEDS, Blocks.MELON_STEM, Blocks.FARMLAND, EnumPlantType.Crop, net.minecraft.world.item.Items.MELON_SEEDS);
        seed(Items.BEETROOT_SEEDS, Blocks.BEETROOTS, Blocks.FARMLAND, EnumPlantType.Crop, net.minecraft.world.item.Items.BEETROOT_SEEDS);
        seed(Items.NETHER_WART, Blocks.NETHER_WART, Blocks.SOUL_SAND, EnumPlantType.Nether, net.minecraft.world.item.Items.NETHER_WART);
        assertInstanceOf(legacyconnector.v1_12_2.net.minecraft.item.ItemBlock.class, Vanilla1122.itemForModern(net.minecraft.world.item.Items.OAK_PLANKS));
    }
}
