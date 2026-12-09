package org.kylepitcock.legacyconnector.compat.mods.redpower;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.codechicken.nei.PositionedStack;
import legacyconnector.v1_7_10.codechicken.nei.recipe.TemplateRecipeHandler;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;
import org.kylepitcock.legacyconnector.compat.nei.NeiBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge;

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

    /** The package of the mod's builds: 1.4.7, then 1.2.5. */
    private static final String[] PACKAGES = {"com.eloraam.redpower.", "eloraam."};

    /** Called once when the NEI plugins load. */
    public static void register() {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        for (String pkg : PACKAGES) {
            try {
                Class.forName(pkg + "core.CoverRecipe", false, cl);
                RedPowerMicroblocksNei.register(pkg, cl);
                break;
            } catch (ClassNotFoundException e) {
                // not this build of the mod, or no mod
            }
        }
        for (String pkg : PACKAGES) {
            try {
                Field list = Class.forName(pkg + "core.CraftLib", true, cl).getDeclaredField("alloyRecipes");
                list.setAccessible(true);
                recipes = list;
                AlloyFurnace handler = new AlloyFurnace();
                NeiBridge.registerCraftingHandler(handler);
                Block appliance = block("BlockAppliance");
                if (appliance == null) return;
                // metadata 0 of the appliance block is the Alloy Furnace, 4 (with the machine module) the Blulectric Alloy Furnace
                NeiBridge.addCatalyst(NeiBridge.handlerId(handler), new ItemStack(appliance, 1, 0));
                try {
                    Class.forName(pkg + "machine.TileBlueAlloyFurnace", false, cl);
                    NeiBridge.addCatalyst(NeiBridge.handlerId(handler), new ItemStack(appliance, 1, 4));
                } catch (ClassNotFoundException e) {
                    // the machine module is not installed
                }
                return;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                LOG.debug("No RedPower alloy furnace recipes: {}", e.toString());
            }
        }
    }

    /** A registered legacy block whose class has this simple name (the mod object that holds the field differs between its builds). */
    private static Block block(String simpleName) {
        for (Object o : ItemBridge.legacyRegistry()) {
            if (o instanceof ItemBlock ib && ib.mcc$block() != null && ib.mcc$block().getClass().getSimpleName().equals(simpleName)) {
                return ib.mcc$block();
            }
        }
        return null;
    }

    /** An ingredient: a stack, or (1.4.7) the mod's {@code OreStack}, an ore dictionary name and a count. */
    private static List<ItemStack> choices(Object o) {
        List<ItemStack> out = new ArrayList<>();
        if (o instanceof ItemStack s) {
            if (s.getItem() != null) out.add(s.copy());
        } else if (o != null && o.getClass().getSimpleName().equals("OreStack")) {
            try {
                String name = (String) o.getClass().getField("material").get(o);
                int count = o.getClass().getField("quantity").getInt(o);
                for (ItemStack s : OreDictionary.getOres(name)) {
                    ItemStack c = s.copy();
                    ItemStack.mcc$set$stackSize(c, count);
                    out.add(c);
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOG.debug("Unreadable RedPower ore ingredient: {}", e.toString());
            }
        }
        return out;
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
                boolean complete = true;
                for (Object o : in) {
                    List<ItemStack> any = choices(o);
                    // a recipe missing an ingredient would be a wrong recipe
                    if (any.isEmpty()) {
                        complete = false;
                        break;
                    }
                    if (focus != null && usage) for (ItemStack s : any) match |= same(s, focus);
                    int i = inputs.size();
                    inputs.add(new PositionedStack(any, 25 + i % 3 * 18, 6 + i / 3 * 18, false));
                }
                if (match && complete && !inputs.isEmpty()) arecipes.add(new Cached(inputs, new PositionedStack(out.copy(), 119, 24, false)));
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
