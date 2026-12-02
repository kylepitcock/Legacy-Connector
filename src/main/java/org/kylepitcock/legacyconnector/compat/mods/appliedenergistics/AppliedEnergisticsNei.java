package org.kylepitcock.legacyconnector.compat.mods.appliedenergistics;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.codechicken.nei.PositionedStack;
import legacyconnector.v1_7_10.codechicken.nei.recipe.TemplateRecipeHandler;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import org.kylepitcock.legacyconnector.compat.nei.NeiBridge;

/**
 * Applied Energistics (1.4.7) keeps the Quartz Grindstone recipes in a manager of its own ({@code AppEng.getGrinderRecipeManage()}, the
 * {@code IGrinderRecipeManager} API) and ships no NEI plugin, so JEI had no category for them. This handler shows that list through the NEI -> JEI
 * bridge with the grindstone as catalyst. Mod specific on purpose (the list is the mod's own API); reads through the mod's class loader and
 * does nothing when the mod is absent.
 */
public final class AppliedEnergisticsNei {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/NEI");
    private static volatile Class<?> MAIN;

    private AppliedEnergisticsNei() {}

    /** Called once when the NEI plugins load. */
    public static void register() {
        try {
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            MAIN = Class.forName("appeng.common.AppEng", true, cl);
            Object manager = MAIN.getMethod("getGrinderRecipeManage").invoke(null);
            if (manager == null) return;
            Grinder handler = new Grinder();
            NeiBridge.registerCraftingHandler(handler);
            try {
                Object stack = Class.forName("appeng.api.Blocks", true, cl).getField("blkGrinder").get(null);
                if (stack instanceof ItemStack s) NeiBridge.addCatalyst(NeiBridge.handlerId(handler), s);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                LOG.debug("No Applied Energistics grinder catalyst: {}", e.toString());
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // Applied Energistics is not loaded
        }
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return a != null && b != null && a.getItem() == b.getItem()
                && (b.getItemDamage() == 32767 || a.getItemDamage() == 32767 || a.getItemDamage() == b.getItemDamage());
    }

    private static Object call(Object target, String method) throws ReflectiveOperationException {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            for (Class<?> i : c.getInterfaces()) {
                try {
                    return i.getMethod(method).invoke(target);
                } catch (NoSuchMethodException e) {
                    // next interface
                }
            }
        }
        return target.getClass().getMethod(method).invoke(target);
    }

    /** Quartz Grindstone: one entry per grinder recipe. */
    public static final class Grinder extends TemplateRecipeHandler {
        private void load(ItemStack focus, boolean usage) {
            try {
                Object manager = MAIN.getMethod("getGrinderRecipeManage").invoke(null);
                List<?> list = new ArrayList<>((List<?>) call(manager, "getRecipes"));
                for (Object r : list) {
                    try {
                        ItemStack in = (ItemStack) call(r, "getInput");
                        ItemStack out = (ItemStack) call(r, "getOutput");
                        if (in == null || out == null || in.getItem() == null || out.getItem() == null) continue;
                        if (focus != null && (usage ? !same(in, focus) : !same(out, focus))) continue;
                        arecipes.add(new Cached(in, out));
                    } catch (ReflectiveOperationException | RuntimeException e) {
                        // a recipe of another shape
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                // nothing to list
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
            return "Quartz Grindstone";
        }

        @Override
        public String getOverlayIdentifier() {
            return "appliedenergistics_grinder";
        }

        private final class Cached extends CachedRecipe {
            private final List<PositionedStack> inputs;
            private final PositionedStack output;

            Cached(ItemStack in, ItemStack out) {
                this.inputs = List.of(new PositionedStack(in.copy(), 30, 24, false));
                this.output = new PositionedStack(out.copy(), 119, 24, false);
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
