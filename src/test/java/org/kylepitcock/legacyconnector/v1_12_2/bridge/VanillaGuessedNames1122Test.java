package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A name that 1.12.2 never registered must not be found through the modern "oak_"/"white_" guess. OpenComputers resolves its recipe
 * ingredient {@code button} by first asking {@code Item.REGISTRY.containsKey("minecraft:button")}; that answered true (as oak_button), so
 * the recipe got a stray item that no real oak button matched, and 1.12's answer (the stone button, found by its "tile.button" name) was
 * never reached.
 */
class VanillaGuessedNames1122Test {
    @BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true); dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void aNameThatOnlyExistsWithAModernPrefixIsNotRegistered() {
        assertFalse(Item.REGISTRY.containsKey(new ResourceLocation("button")));
        assertFalse(Block.REGISTRY.containsKey(new ResourceLocation("minecraft", "button")));
    }

    @Test void realLegacyNamesStillResolve() {
        assertSame(legacyconnector.v1_12_2.net.minecraft.init.Blocks.WOODEN_BUTTON, Block.REGISTRY.getObject(new ResourceLocation("wooden_button")));
        assertSame(legacyconnector.v1_12_2.net.minecraft.init.Blocks.OAK_FENCE, Block.REGISTRY.getObject(new ResourceLocation("fence")));
        assertNotNull(Item.REGISTRY.getObject(new ResourceLocation("stone_button")));
        // a modern-only vanilla item that 1.12 mods may name exactly still resolves
        assertNotNull(Item.REGISTRY.getObject(new ResourceLocation("copper_ingot")));
    }

    @Test void theFirstBlockNamedTileButtonIsTheStoneButton() {
        Block stone = legacyconnector.v1_12_2.net.minecraft.init.Blocks.STONE_BUTTON; // loads the vanilla blocks, as a running game has
        assertEquals("tile.button", stone.getUnlocalizedName());
        Block first = null;
        for (Block b : Block.REGISTRY) if ("tile.button".equals(b.getUnlocalizedName())) { first = b; break; }
        assertSame(stone, first);
        // the recipe's stack (new ItemStack(block)) and a stone button from the crafting grid are the same legacy item
        var fromGrid = Stacks1122.fromModern(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE_BUTTON)).getItem();
        assertSame(Item.getItemFromBlock(stone), fromGrid);
    }
}
