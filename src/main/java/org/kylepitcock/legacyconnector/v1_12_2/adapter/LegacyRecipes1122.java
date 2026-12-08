package org.kylepitcock.legacyconnector.v1_12_2.adapter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import legacyconnector.v1_12_2.net.minecraft.inventory.Container;
import legacyconnector.v1_12_2.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_12_2.net.minecraft.item.crafting.IRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Registries1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122;

/**
 * 1.12.2 crafting recipes that a data pack recipe alone cannot express. A mod's SUBCLASS of the shaped or shapeless recipe classes with
 * its own matching or result (upgrade recipes that keep the input's NBT, upgrade kits that only fit one tier) is generated with the
 * data pack's pattern, so recipe viewers show it normally, while matching and the result come from the legacy object. An ingredient that
 * a mod registered as a stack with NBT matches by item as 1.12 did, but is shown with that NBT.
 */
public final class LegacyRecipes1122 {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Recipes");
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, "legacyconnector");
    private static final DeferredRegister<IngredientType<?>> INGREDIENTS = DeferredRegister.create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, "legacyconnector");
    private static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<Shaped>> SHAPED = SERIALIZERS.register("legacy_shaped_1122", ShapedSerializer::new);
    private static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<Shapeless>> SHAPELESS = SERIALIZERS.register("legacy_shapeless_1122", ShapelessSerializer::new);
    private static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<Custom>> CUSTOM = SERIALIZERS.register("legacy_custom_1122", CustomSerializer::new);
    private static final DeferredHolder<IngredientType<?>, IngredientType<ShownStacks>> SHOWN = INGREDIENTS.register("legacy_stacks",
            () -> new IngredientType<>(ShownStacks.CODEC));

    private static int failures;

    private LegacyRecipes1122() {}

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
        INGREDIENTS.register(modBus);
    }

    public static String shapedType() {
        return "legacyconnector:legacy_shaped_1122";
    }

    public static String shapelessType() {
        return "legacyconnector:legacy_shapeless_1122";
    }

    /** A recipe class of the mod's own (neither shaped nor shapeless): matching, result and leftovers are all the legacy object's. */
    public static String customType() {
        return "legacyconnector:legacy_custom_1122";
    }

    /** Whether a mod class between the recipe's class and the layer's own declares matching or result logic. */
    public static boolean overridesLogic(IRecipe recipe) {
        for (Class<?> c = recipe.getClass(); c != null && !c.getName().startsWith("legacyconnector."); c = c.getSuperclass()) {
            try {
                for (var m : c.getDeclaredMethods()) {
                    if (m.isBridge() || java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
                    if (m.getName().equals("getCraftingResult") && m.getParameterCount() == 1
                            || m.getName().equals("matches") && m.getParameterCount() == 2) return true;
                }
            } catch (LinkageError e) {
                return false;
            }
        }
        return false;
    }

    /** The registry by name: a crafting grid asks every delegating recipe, so a scan of the registry per question is too slow. */
    private static final java.util.Map<String, IRecipe> BY_NAME = new java.util.concurrent.ConcurrentHashMap<>();

    private static IRecipe legacy(ResourceLocation name) {
        String id = name.toString();
        IRecipe known = BY_NAME.get(id);
        if (known != null && Registries1122.RECIPES.containsValue(known)) return known;
        BY_NAME.clear();
        for (var e : Registries1122.RECIPES.getEntries()) {
            if (e.getKey() != null) BY_NAME.put(e.getKey().toString(), e.getValue());
        }
        return BY_NAME.get(id);
    }

    /** The grid as the legacy code expects it: a crafting table's 3x3 (or larger), the trimmed input in its upper left. */
    private static InventoryCrafting grid(CraftingInput input) {
        InventoryCrafting grid = new InventoryCrafting((Container) null, Math.max(3, input.width()), Math.max(3, input.height()));
        for (int y = 0; y < input.height(); y++) {
            for (int x = 0; x < input.width(); x++) {
                grid.setInventorySlotContents(x + y * grid.getWidth(), Stacks1122.fromModern(input.getItem(x, y)));
            }
        }
        return grid;
    }

    private static void failed(ResourceLocation name, Throwable e) {
        if (failures++ < 5 || failures % 500 == 0) LOG.warn("The 1.12.2 recipe {} failed ({} so far): {}", name, failures, e.toString());
    }

    private static boolean matches(ResourceLocation name, CraftingInput input, Level level) {
        IRecipe r = legacy(name);
        if (r == null || input.isEmpty()) return false;
        try {
            InventoryCrafting grid = grid(input);
            if (!r.matches(grid, WorldBridge1122.wrap(level))) return false;
            var out = r.getCraftingResult(grid);
            return out != null && !out.isEmpty();
        } catch (RuntimeException | LinkageError e) {
            failed(name, e);
            return false;
        }
    }

    private static ItemStack assemble(ResourceLocation name, CraftingInput input) {
        IRecipe r = legacy(name);
        if (r == null) return ItemStack.EMPTY;
        try {
            var out = r.getCraftingResult(grid(input));
            return out == null ? ItemStack.EMPTY : Stacks1122.toModern(out).copy();
        } catch (RuntimeException | LinkageError e) {
            failed(name, e);
            return ItemStack.EMPTY;
        }
    }

    private static final class Shaped extends ShapedRecipe {
        private final ShapedRecipePattern pattern;
        private final ItemStack base;
        private final ResourceLocation name;

        Shaped(ShapedRecipePattern pattern, ItemStack base, ResourceLocation name) {
            super("", CraftingBookCategory.MISC, pattern, base, false);
            this.pattern = pattern;
            this.base = base;
            this.name = name;
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            return LegacyRecipes1122.matches(name, input, level);
        }

        @Override
        public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
            return LegacyRecipes1122.assemble(name, input);
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return SHAPED.get();
        }
    }

    private static final class Shapeless extends ShapelessRecipe {
        private final ItemStack base;
        private final ResourceLocation name;

        Shapeless(List<Ingredient> ingredients, ItemStack base, ResourceLocation name) {
            super("", CraftingBookCategory.MISC, base, NonNullList.copyOf(ingredients));
            this.base = base;
            this.name = name;
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            return LegacyRecipes1122.matches(name, input, level);
        }

        @Override
        public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
            return LegacyRecipes1122.assemble(name, input);
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return SHAPELESS.get();
        }
    }

    /** Special, so recipe books and viewers leave it to the mod's own JEI wrappers (1.12 JEI did not show unknown recipe classes either). */
    private static final class Custom extends net.minecraft.world.item.crafting.CustomRecipe {
        private final ResourceLocation name;

        Custom(ResourceLocation name) {
            super(CraftingBookCategory.MISC);
            this.name = name;
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            return LegacyRecipes1122.matches(name, input, level);
        }

        @Override
        public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
            return LegacyRecipes1122.assemble(name, input);
        }

        @Override
        public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
            IRecipe r = legacy(name);
            if (r == null) return super.getRemainingItems(input);
            try {
                InventoryCrafting grid = grid(input);
                var left = r.getRemainingItems(grid);
                NonNullList<ItemStack> out = NonNullList.withSize(input.size(), ItemStack.EMPTY);
                for (int y = 0; y < input.height(); y++) {
                    for (int x = 0; x < input.width(); x++) {
                        int slot = x + y * grid.getWidth();
                        if (left != null && slot < left.size()) out.set(x + y * input.width(), Stacks1122.toModern(left.get(slot)).copy());
                    }
                }
                return out;
            } catch (RuntimeException | LinkageError e) {
                failed(name, e);
                return super.getRemainingItems(input);
            }
        }

        @Override
        public boolean canCraftInDimensions(int width, int height) {
            return true;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return CUSTOM.get();
        }
    }

    private static final class CustomSerializer implements RecipeSerializer<Custom> {
        private static final MapCodec<Custom> CODEC = ResourceLocation.CODEC.fieldOf("legacy").xmap(Custom::new, r -> r.name);
        private static final StreamCodec<RegistryFriendlyByteBuf, Custom> STREAM = StreamCodec.composite(ResourceLocation.STREAM_CODEC, r -> r.name, Custom::new);

        @Override
        public MapCodec<Custom> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Custom> streamCodec() {
            return STREAM;
        }
    }

    private static final class ShapedSerializer implements RecipeSerializer<Shaped> {
        private static final MapCodec<Shaped> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                ShapedRecipePattern.MAP_CODEC.forGetter(r -> r.pattern),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.base),
                ResourceLocation.CODEC.fieldOf("legacy").forGetter(r -> r.name)).apply(i, Shaped::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, Shaped> STREAM = StreamCodec.composite(
                ShapedRecipePattern.STREAM_CODEC, r -> r.pattern, ItemStack.STREAM_CODEC, r -> r.base, ResourceLocation.STREAM_CODEC, r -> r.name,
                Shaped::new);

        @Override
        public MapCodec<Shaped> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Shaped> streamCodec() {
            return STREAM;
        }
    }

    private static final class ShapelessSerializer implements RecipeSerializer<Shapeless> {
        private static final MapCodec<Shapeless> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Ingredient.CODEC_NONEMPTY.listOf().fieldOf("ingredients").forGetter(r -> (List<Ingredient>) r.getIngredients()),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.base),
                ResourceLocation.CODEC.fieldOf("legacy").forGetter(r -> r.name)).apply(i, Shapeless::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, Shapeless> STREAM = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), r -> (List<Ingredient>) r.getIngredients(),
                ItemStack.STREAM_CODEC, r -> r.base, ResourceLocation.STREAM_CODEC, r -> r.name, Shapeless::new);

        @Override
        public MapCodec<Shapeless> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Shapeless> streamCodec() {
            return STREAM;
        }
    }

    /** Matches by item, as a 1.12 stack ingredient did (NBT ignored); shows the registered stacks with their NBT. */
    public record ShownStacks(List<ItemStack> stacks) implements ICustomIngredient {
        static final MapCodec<ShownStacks> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.list(ItemStack.STRICT_CODEC).fieldOf("stacks").forGetter(ShownStacks::stacks)).apply(i, ShownStacks::new));

        public static Ingredient of(List<ItemStack> stacks) {
            return new ShownStacks(new ArrayList<>(stacks)).toVanilla();
        }

        @Override
        public boolean test(ItemStack stack) {
            for (ItemStack s : stacks) {
                if (stack.is(s.getItem())) return true;
            }
            return false;
        }

        @Override
        public Stream<ItemStack> getItems() {
            return stacks.stream();
        }

        @Override
        public boolean isSimple() {
            return true;
        }

        @Override
        public IngredientType<?> getType() {
            return SHOWN.get();
        }
    }
}
