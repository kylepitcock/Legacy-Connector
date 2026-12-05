package org.kylepitcock.legacyconnector.compat.mods.redpower;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.codechicken.nei.PositionedStack;
import legacyconnector.v1_7_10.codechicken.nei.recipe.TemplateRecipeHandler;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import org.kylepitcock.legacyconnector.compat.nei.NeiBridge;

/**
 * RedPower 2 keeps its Alloy Furnace recipes in a list of its own ({@code CraftLib.alloyRecipes}: pairs of ingredient array and result) and
 * shows them in no recipe viewer. This handler shows the list through the NEI -> JEI bridge, with the furnace as the category's catalyst.
 * Mod specific on purpose (the list is the mod's own, not a registry the layer could read generically); does nothing when RedPower is absent.
 */
public final class RedPowerNei {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/NEI");

    /** The mod's recipe list, found when the NEI plugins load (the loader the handler is asked on later is not the mod's). */
    private static volatile Field recipes;

    private RedPowerNei() {}

    /** Called once when the NEI plugins load. */
    public static void register() {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        try {
            Field list = Class.forName("com.eloraam.redpower.core.CraftLib", true, cl).getDeclaredField("alloyRecipes");
            list.setAccessible(true);
            recipes = list;
            AlloyFurnace handler = new AlloyFurnace();
            NeiBridge.registerCraftingHandler(handler);
            Object block = Class.forName("com.eloraam.redpower.RedPowerBase", true, cl).getField("blockAppliance").get(null);
            // metadata 0 of the appliance block is the Alloy Furnace
            if (block instanceof Block b) NeiBridge.addCatalyst(NeiBridge.handlerId(handler), new ItemStack(b, 1, 0));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.debug("No RedPower alloy furnace recipes: {}", e.toString());
        }
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return a != null && b != null && a.getItem() == b.getItem()
                && (b.getItemDamage() == 32767 || a.getItemDamage() == 32767 || a.getItemDamage() == b.getItemDamage());
    }

    public static final class AlloyFurnace extends TemplateRecipeHandler {
        private void load(ItemStack focus, boolean usage) {
            List<?> list;
            try {
                list = new ArrayList<>((List<?>) recipes.get(null));
            } catch (ReflectiveOperationException | RuntimeException e) {
                return;
            }
            for (Object entry : list) {
                if (!(entry instanceof List<?> pair) || pair.size() != 2) continue;
                if (!(pair.get(0) instanceof Object[] in) || !(pair.get(1) instanceof ItemStack out) || out.getItem() == null) continue;
                boolean match = focus == null || !usage && same(out, focus);
                List<PositionedStack> inputs = new ArrayList<>();
                for (Object o : in) {
                    if (!(o instanceof ItemStack s) || s.getItem() == null) continue;
                    if (focus != null && usage && same(s, focus)) match = true;
                    int i = inputs.size();
                    inputs.add(new PositionedStack(s.copy(), 25 + i % 3 * 18, 6 + i / 3 * 18, false));
                }
                if (match && !inputs.isEmpty()) arecipes.add(new Cached(inputs, new PositionedStack(out.copy(), 119, 24, false)));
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
            return "Alloy Furnace";
        }

        @Override
        public String getOverlayIdentifier() {
            return "redpower_alloy_furnace";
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
