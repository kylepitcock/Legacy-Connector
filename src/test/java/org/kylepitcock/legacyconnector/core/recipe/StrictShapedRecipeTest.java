package org.kylepitcock.legacyconnector.core.recipe;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StrictShapedRecipeTest {
    @BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var sync = net.neoforged.neoforge.registries.BaseMappedRegistry.class.getDeclaredMethod("setSync", boolean.class);
        sync.setAccessible(true);
        sync.invoke(BuiltInRegistries.ITEM, true);
        sync.invoke(BuiltInRegistries.DATA_COMPONENT_TYPE, true);
    }

    private static StrictShapedRecipe recipe() {
        var json = JsonParser.parseString("""
                {"group":"probe","category":"equipment","pattern":["A "," B"],
                 "key":{"A":{"item":"minecraft:stone"},"B":{"item":"minecraft:dirt"}},
                 "result":{"id":"minecraft:diamond","count":2},"show_notification":false}
                """);
        return StrictShapedRecipe.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    private static CraftingInput input(ItemStack... stacks) { return CraftingInput.of(2, 2, List.of(stacks)); }
    private static ItemStack stone() { return new ItemStack(Items.STONE); }
    private static ItemStack dirt() { return new ItemStack(Items.DIRT); }

    private static void assertOrientation(StrictShapedRecipe recipe) {
        var expected = input(stone(), ItemStack.EMPTY, ItemStack.EMPTY, dirt());
        var mirror = input(ItemStack.EMPTY, stone(), dirt(), ItemStack.EMPTY);
        var flipped = input(dirt(), ItemStack.EMPTY, ItemStack.EMPTY, stone());
        assertTrue(recipe.matches(expected, null));
        assertFalse(recipe.matches(mirror, null));
        assertFalse(recipe.matches(flipped, null));
        assertFalse(recipe.matches(input(stone(), dirt(), ItemStack.EMPTY, dirt()), null));
        assertFalse(recipe.matches(CraftingInput.of(1, 1, List.of(stone())), null));
        assertTrue(recipe.canCraftInDimensions(3, 3));
        assertEquals(2, recipe.assemble(expected, null).getCount());
        assertEquals("probe", recipe.getGroup());
        assertFalse(recipe.showNotification());
    }

    @Test void jsonAndNetworkKeepAuthoredOrientation() {
        var original = recipe();
        assertOrientation(original);
        var mirror = input(ItemStack.EMPTY, stone(), dirt(), ItemStack.EMPTY);
        var vanillaJson = StrictShapedRecipe.CODEC.codec().encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        assertTrue(RecipeSerializer.SHAPED_RECIPE.codec().codec().parse(JsonOps.INSTANCE, vanillaJson).getOrThrow().matches(mirror, null));
        assertOrientation(StrictShapedRecipe.CODEC.codec().parse(JsonOps.INSTANCE, vanillaJson).getOrThrow());
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        try {
            StrictShapedRecipe.STREAM.encode(buf, original);
            assertOrientation(StrictShapedRecipe.STREAM.decode(buf));
        } finally { buf.release(); }
    }

    @Test void shiftedWithinLargerGridKeepsOrientation() {
        var input = CraftingInput.of(3, 3, List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                ItemStack.EMPTY, stone(), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, dirt()));
        assertTrue(recipe().matches(input, null));
    }
}
