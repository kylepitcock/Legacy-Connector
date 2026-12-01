package org.kylepitcock.legacyconnector.compat.mods.buildcraft;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import legacyconnector.v1_7_10.codechicken.nei.PositionedStack;
import legacyconnector.v1_7_10.codechicken.nei.recipe.TemplateRecipeHandler;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import org.kylepitcock.legacyconnector.compat.nei.NeiBridge;

/**
 * BuildCraft (1.4.7 to 1.6.4) keeps its Refinery recipes (one or two liquids in, one liquid out: oil to fuel) in
 * {@code RefineryRecipe.getRecipes()} and ships no NEI plugin. This handler lists them through the NEI -> JEI bridge as fluid slots, so
 * JEI gets a Refinery category and "uses" of oil find it. Mod specific on purpose, like {@link AssemblyTableNei}; read by reflection,
 * does nothing when the mod is absent.
 */
public final class RefineryNei extends TemplateRecipeHandler {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/NEI");

    /** Called once when the NEI plugins load: registers the handler when the recipe set exists. */
    public static void register() {
        if (recipes() == null) return;
        RefineryNei handler = new RefineryNei();
        NeiBridge.registerCraftingHandler(handler);
        try {
            Class<?> factory = Class.forName("buildcraft.BuildCraftFactory", true, Thread.currentThread().getContextClassLoader());
            Object block = factory.getField("refineryBlock").get(null);
            if (block instanceof legacyconnector.v1_7_10.net.minecraft.block.Block b) NeiBridge.addCatalyst(NeiBridge.handlerId(handler), new ItemStack(b, 1, 0));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.debug("No Refinery catalyst: {}", e.toString());
        }
    }

    private static Collection<?> recipes() {
        try {
            Class<?> recipe = Class.forName("buildcraft.api.recipes.RefineryRecipe", true, Thread.currentThread().getContextClassLoader());
            return recipe.getMethod("getRecipes").invoke(null) instanceof Collection<?> c ? c : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    @Override
    public void loadCraftingRecipes(String outputId, Object... results) {
        if (!getOverlayIdentifier().equals(outputId)) return;
        Collection<?> all = recipes();
        if (all == null) return;
        for (Object r : new ArrayList<>(all)) {
            try {
                Class<?> c = r.getClass();
                Cached cached = new Cached(c.getField("ingredient1").get(r), c.getField("ingredient2").get(r), c.getField("result").get(r));
                if (!cached.out.isEmpty()) arecipes.add(cached);
            } catch (ReflectiveOperationException | RuntimeException e) {
                // a recipe of another shape
            }
        }
    }

    @Override
    public String getRecipeName() {
        return "Refinery";
    }

    /** The id the bridge lists all of this handler's recipes under. */
    @Override
    public String getOverlayIdentifier() {
        return "buildcraft_refinery";
    }

    @Override
    public String getGuiTexture() {
        return null;
    }

    private final class Cached extends CachedRecipe implements NeiBridge.FluidSlots {
        private final List<NeiBridge.Slot> in = new ArrayList<>();
        private final List<NeiBridge.Slot> out = new ArrayList<>();

        Cached(Object first, Object second, Object result) {
            NeiBridge.Slot a = NeiBridge.fluidSlot(first, 30, 24);
            NeiBridge.Slot b = NeiBridge.fluidSlot(second, 50, 24);
            NeiBridge.Slot r = NeiBridge.fluidSlot(result, 120, 24);
            if (a != null) in.add(a);
            if (b != null) in.add(b);
            if (r != null && !in.isEmpty()) out.add(r);
        }

        @Override
        public PositionedStack getResult() {
            return null;
        }

        @Override
        public List<NeiBridge.Slot> fluidInputs() {
            return in;
        }

        @Override
        public List<NeiBridge.Slot> fluidOutputs() {
            return out;
        }
    }
}
