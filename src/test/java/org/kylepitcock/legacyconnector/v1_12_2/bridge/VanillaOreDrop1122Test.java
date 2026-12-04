package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.init.Items;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class VanillaOreDrop1122Test {
    @BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void legacyVanillaOreDropsAndFortuneRetainWrapperIdentity() {
        var block = Vanilla1122.block("DIAMOND_ORE");
        var modern = net.minecraft.world.level.block.Blocks.DIAMOND_ORE;
        var reverse = Vanilla1122.blockForModern(modern);
        assertSame(reverse, Vanilla1122.blockForModern(modern));
        assertSame(Items.DIAMOND, block.getItemDropped(block.getDefaultState(), new Random(1), 0));
        assertSame(Items.DIAMOND, reverse.getItemDropped(reverse.getDefaultState(), new Random(1), 0));
        assertSame(Item.getItemFromBlock(block), block.mcc$silkTouchDrop(block.getDefaultState()).getItem());
        Random actual = new Random(42), expected = new Random(42);
        for (int i = 0; i < 50; i++) assertEquals(Math.max(0, expected.nextInt(5) - 1) + 1, block.quantityDroppedWithBonus(3, actual));
        for (int i = 0; i < 30; i++) { int xp = block.getExpDrop(block.getDefaultState(), null, null, 0); assertTrue(xp >= 3 && xp <= 7); }
    }

    @Test void gemsMetadataAndReverseQuartzAreCorrect() {
        String[] names = {"COAL_ORE", "DIAMOND_ORE", "LAPIS_ORE", "EMERALD_ORE", "QUARTZ_ORE"};
        Item[] items = {Items.COAL, Items.DIAMOND, Items.DYE, Items.EMERALD, Items.QUARTZ};
        for (int i = 0; i < names.length; i++) {
            var ore = Vanilla1122.block(names[i]);
            assertSame(items[i], ore.getItemDropped(ore.getDefaultState(), new Random(1), 0), names[i]);
            assertEquals(names[i].equals("LAPIS_ORE") ? 4 : 0, ore.damageDropped(ore.getDefaultState()), names[i]);
        }
        var reverse = Vanilla1122.blockForModern(net.minecraft.world.level.block.Blocks.NETHER_QUARTZ_ORE);
        assertSame(Items.QUARTZ, reverse.getItemDropped(reverse.getDefaultState(), new Random(1), 0));
        for (String name : new String[]{"IRON_ORE", "GOLD_ORE"}) {
            var ore = Vanilla1122.block(name);
            assertSame(Item.getItemFromBlock(ore), ore.getItemDropped(ore.getDefaultState(), new Random(1), 0), name);
            assertEquals(1, ore.quantityDroppedWithBonus(3, new Random(7)), name);
            assertEquals(0, ore.getExpDrop(ore.getDefaultState(), null, null, 0), name);
        }
    }
    @Test void quartzRenameDoesNotChangeGenericNamedMatching() {
        var unrelated = new Vanilla1122.VanillaBlock(legacyconnector.v1_12_2.net.minecraft.block.material.Material.ROCK);
        unrelated.setRegistryName("example", "nether_quartz_ore");
        assertFalse(legacyconnector.v1_12_2.net.minecraft.block.Block.mcc$named(unrelated, "quartz_ore"));
    }

    @Test void foreignOreBoundToModernQuartzDoesNotGainVanillaQuartzDrop() {
        var foreign = new legacyconnector.v1_12_2.net.minecraft.block.BlockOre();
        foreign.setRegistryName("example", "foreign_ore");
        foreign.mcc$modern = net.minecraft.world.level.block.Blocks.NETHER_QUARTZ_ORE;
        assertNotSame(Items.QUARTZ, foreign.getItemDropped(foreign.getDefaultState(), new Random(1), 0));
    }

    @Test void defaultDropsCarryLapisMetadataAndSelfDroppingOres() {
        var lapis = Vanilla1122.block("LAPIS_ORE");
        var drops = lapis.mcc$defaultDrops(lapis.getDefaultState(), 0);
        assertTrue(drops.size() >= 4 && drops.size() <= 8);
        for (var drop : drops) {
            assertSame(Items.DYE, drop.getItem());
            assertEquals(4, drop.getMetadata());
            assertSame(net.minecraft.world.item.Items.LAPIS_LAZULI, Stacks1122.toModern(drop).getItem());
        }
        for (String name : new String[]{"IRON_ORE", "GOLD_ORE"}) {
            var ore = Vanilla1122.block(name);
            var self = ore.mcc$defaultDrops(ore.getDefaultState(), 3);
            assertEquals(1, self.size());
            assertSame(Item.getItemFromBlock(ore), self.get(0).getItem());
            assertSame(Item.getItemFromBlock(ore), ore.mcc$silkTouchDrop(ore.getDefaultState()).getItem());
        }
    }

    @Test void redstoneOreUsesDistinctLegacyFortuneRule() {
        for (String name : new String[]{"REDSTONE_ORE", "LIT_REDSTONE_ORE"}) {
            var ore = Vanilla1122.block(name);
            assertSame(Items.REDSTONE, ore.getItemDropped(ore.getDefaultState(), new Random(1), 0));
            Random actual = new Random(42), expected = new Random(42);
            for (int i = 0; i < 50; i++) assertEquals(4 + expected.nextInt(2) + expected.nextInt(4), ore.quantityDroppedWithBonus(3, actual));
            for (int i = 0; i < 30; i++) { int xp = ore.getExpDrop(ore.getDefaultState(), null, null, 0); assertTrue(xp >= 1 && xp <= 5); }
            assertSame(Item.getItemFromBlock(legacyconnector.v1_12_2.net.minecraft.init.Blocks.REDSTONE_ORE), ore.mcc$silkTouchDrop(ore.getDefaultState()).getItem());
        }
    }

}
