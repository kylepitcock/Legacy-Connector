package org.kylepitcock.legacyconnector.compat.mods.redpower;

import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_7_10.codechicken.nei.PositionedStack;
import legacyconnector.v1_7_10.codechicken.nei.recipe.TemplateRecipeHandler;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.init.Blocks;
import legacyconnector.v1_7_10.net.minecraft.inventory.Container;
import legacyconnector.v1_7_10.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.IRecipe;
import org.kylepitcock.legacyconnector.compat.nei.NeiBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge;

/**
 * RedPower 2 crafts all its microblocks with one recipe class ({@code CoverRecipe}) that works the result out from whatever lies in the
 * grid, so a recipe viewer has nothing to list. This handler asks that recipe about every arrangement it knows (a saw above or beside a
 * block or cover, one cover alone, a row of equal covers, a ring of eight), starting from each material's full block and following every
 * cover that comes out. Mod specific on purpose; does nothing when RedPower is absent.
 */
public final class RedPowerMicroblocksNei {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/NEI");
    /** The material number is one byte of a cover's damage value. */
    private static final int MATERIALS = 256;

    private static volatile IRecipe coverRecipe;
    private static volatile Method materialStack;
    private static List<Entry> entries;

    private RedPowerMicroblocksNei() {}

    /** One arrangement of the 3x3 grid (slot to the stacks that serve there) and what it makes. */
    private record Entry(Map<Integer, List<ItemStack>> grid, ItemStack result) {}

    /** Called once when the NEI plugins load, with the package of the mod's build. */
    static void register(String pkg, ClassLoader cl) {
        try {
            coverRecipe = (IRecipe) Class.forName(pkg + "core.CoverRecipe", true, cl).getDeclaredConstructor().newInstance();
            materialStack = Class.forName(pkg + "core.CoverLib", true, cl).getMethod("getItemStack", int.class);
            Handler handler = new Handler();
            NeiBridge.registerCraftingHandler(handler);
            NeiBridge.addCatalyst(NeiBridge.handlerId(handler), new ItemStack(Blocks.crafting_table));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.debug("No RedPower microblock recipes: {}", e.toString());
        }
    }

    private static synchronized List<Entry> entries() {
        if (entries != null) return entries;
        List<Entry> out = new ArrayList<>();
        try {
            Item cover = coverRecipe.getRecipeOutput().getItem();
            List<ItemStack> saws = new ArrayList<>();
            for (Object o : ItemBridge.legacyRegistry()) {
                if (o instanceof Item item && item.getClass().getSimpleName().startsWith("ItemHandsaw")) saws.add(new ItemStack(item));
            }
            Set<Integer> seen = new HashSet<>();
            var queue = new ArrayDeque<ItemStack>();
            for (int m = 0; m < MATERIALS; m++) {
                ItemStack full = materialStack.invoke(null, m) instanceof ItemStack s && s.getItem() != null ? s : null;
                if (full == null) continue;
                queue.add(full);
                while (!queue.isEmpty()) {
                    for (Entry e : recipesWith(queue.poll(), saws)) {
                        out.add(e);
                        if (e.result().getItem() == cover && seen.add(e.result().getItemDamage())) queue.add(e.result());
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warn("Could not list the RedPower microblock recipes: {}", e.toString());
        }
        entries = out;
        return out;
    }

    private static List<Entry> recipesWith(ItemStack input, List<ItemStack> saws) {
        List<Entry> out = new ArrayList<>();
        // the saw above the piece, then beside it: the two cut different shapes. All saws that are sharp enough share one entry.
        for (int at : new int[] {3, 1}) {
            Map<Integer, Entry> byResult = new LinkedHashMap<>();
            for (ItemStack saw : saws) {
                ItemStack result = craft(Map.of(0, saw, at, input));
                if (result == null) continue;
                byResult.computeIfAbsent(result.getItemDamage(),
                        k -> new Entry(new LinkedHashMap<>(Map.of(0, new ArrayList<>(), at, List.of(input))), result)).grid().get(0).add(saw);
            }
            out.addAll(byResult.values());
        }
        // one piece alone, then two to eight of it in a row, then eight around an empty middle
        for (int n = 1; n <= 9; n++) {
            Map<Integer, ItemStack> grid = new LinkedHashMap<>();
            for (int slot = 0; slot < (n == 9 ? 9 : n); slot++) {
                if (n != 9 || slot != 4) grid.put(slot, input);
            }
            ItemStack result = craft(grid);
            if (result == null) continue;
            Map<Integer, List<ItemStack>> shown = new LinkedHashMap<>();
            grid.forEach((slot, stack) -> shown.put(slot, List.of(stack)));
            out.add(new Entry(shown, result));
        }
        return out;
    }

    private static ItemStack craft(Map<Integer, ItemStack> grid) {
        InventoryCrafting inv = new InventoryCrafting(new Container() {
            @Override
            public boolean canInteractWith(EntityPlayer player) {
                return true;
            }
        }, 3, 3);
        grid.forEach((slot, stack) -> inv.setInventorySlotContents(slot, stack.copy()));
        if (!coverRecipe.matches(inv, null)) return null;
        ItemStack result = coverRecipe.getCraftingResult(inv);
        return result != null && result.getItem() != null ? result : null;
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return a.getItem() == b.getItem() && a.getItemDamage() == b.getItemDamage();
    }

    public static final class Handler extends TemplateRecipeHandler {
        private void load(ItemStack focus, boolean usage) {
            for (Entry e : entries()) {
                if (focus != null && (usage ? e.grid().values().stream().noneMatch(any -> any.stream().anyMatch(s -> same(s, focus)))
                        : !same(e.result(), focus))) continue;
                List<PositionedStack> inputs = new ArrayList<>();
                e.grid().forEach((slot, any) -> inputs.add(new PositionedStack(any, 25 + slot % 3 * 18, 6 + slot / 3 * 18, false)));
                arecipes.add(new Cached(inputs, new PositionedStack(e.result().copy(), 119, 24, false)));
            }
        }

        @Override
        public void loadCraftingRecipes(String outputId, Object... results) {
            if ("item".equals(outputId) && results.length > 0 && results[0] instanceof ItemStack s) load(s, false);
            else if (!"item".equals(outputId)) load(null, false);
        }

        @Override
        public void loadCraftingRecipes(ItemStack result) {
            load(result, false);
        }

        @Override
        public void loadUsageRecipes(ItemStack ingredient) {
            load(ingredient, true);
        }

        @Override
        public String getGuiTexture() {
            return null;
        }

        @Override
        public String getRecipeName() {
            return "Microblocks";
        }

        @Override
        public String getOverlayIdentifier() {
            return "redpower_microblocks";
        }

        private final class Cached extends CachedRecipe {
            private final List<PositionedStack> inputs;
            private final PositionedStack output;

            Cached(List<PositionedStack> inputs, PositionedStack output) {
                this.inputs = inputs;
                this.output = output;
            }

            @Override
            public PositionedStack getResult() {
                return output;
            }

            @Override
            public List<PositionedStack> getIngredients() {
                return inputs;
            }
        }
    }
}
