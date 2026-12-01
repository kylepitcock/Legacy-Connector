package org.kylepitcock.legacyconnector.compat.mods.forestry;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_7_10.codechicken.nei.PositionedStack;
import legacyconnector.v1_7_10.codechicken.nei.recipe.TemplateRecipeHandler;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import org.kylepitcock.legacyconnector.compat.nei.NeiBridge;

/**
 * Forestry (1.4.7 to 1.5.2) keeps the recipes of its machines (Carpenter, Squeezer, Centrifuge, Fermenter, Still, Bottler, Moistener,
 * Thermionic Fabricator) in static lists of its recipe managers ({@code MachineCarpenter.RecipeManager.recipes}, ...) and ships no NEI
 * plugin; its {@code ICraftingProvider.getRecipes()} is broken in these versions (returns a map cast to a list). These handlers list the
 * managers' recipes through the NEI -> JEI bridge (items as item slots, liquids as fluid slots), one JEI category per machine with the
 * machine as catalyst. Mod specific on purpose (the lists are the mod's internals, not a registry the layer could read generically); read by
 * reflection, does nothing when Forestry is absent.
 */
public final class ForestryNei {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/NEI");
    private static final String GADGETS = "forestry.factory.gadgets.Machine";

    private ForestryNei() {}

    /** Called once when the NEI plugins load. */
    public static void register() {
        if (list("Carpenter") == null) return; // Forestry is not loaded (or has another layout)
        for (Machine m : List.of(new Carpenter(), new Squeezer(), new Centrifuge(), new Fermenter(), new Still(), new Bottler(), new Moistener(),
                new Fabricator())) {
            if (list(m.machine) == null) continue;
            NeiBridge.registerCraftingHandler(m);
            ItemStack catalyst = machineStack(m.getRecipeName());
            if (catalyst != null) NeiBridge.addCatalyst(NeiBridge.handlerId(m), catalyst);
            else LOG.debug("No Forestry catalyst for {}", m.getRecipeName());
        }
    }

    /** The static {@code recipes} list of a machine's recipe manager, or null. */
    static List<?> list(String machine) {
        return list(machine, "recipes");
    }

    static List<?> list(String machine, String field) {
        try {
            Class<?> manager = Class.forName(GADGETS + machine + "$RecipeManager", true, Thread.currentThread().getContextClassLoader());
            Field f = manager.getDeclaredField(field);
            f.setAccessible(true);
            return f.get(null) instanceof List<?> l ? new ArrayList<>(l) : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    static Object get(Object target, String field) {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(field);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException e) {
                // the superclass
            } catch (ReflectiveOperationException | RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    /** The machine block's stack named like the machine (the machines are subtypes of a few blocks), from NEI's item list. */
    private static ItemStack machineStack(String name) {
        List<ItemStack> items = legacyconnector.v1_7_10.codechicken.nei.ItemList.items;
        if (items == null) return null;
        for (ItemStack s : items) {
            try {
                if (s == null || !(s.getItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBlock)) continue;
                if (!s.getItem().getClass().getName().startsWith("forestry.")) continue;
                String shown = s.getDisplayName();
                if (shown != null && shown.replaceAll("§.", "").trim().equalsIgnoreCase(name)) return s.copy();
            } catch (RuntimeException | LinkageError e) {
                // a nameless subtype
            }
        }
        return null;
    }

    /** The stacks a recipe ingredient stands for: a stack, or a list of them (an ore dictionary entry). */
    static List<ItemStack> stacks(Object ingredient) {
        List<ItemStack> out = new ArrayList<>();
        if (ingredient instanceof ItemStack s) {
            out.add(s);
        } else if (ingredient instanceof Collection<?> c) {
            for (Object o : c) if (o instanceof ItemStack s) out.add(s);
        } else if (ingredient instanceof String ore) {
            out.addAll(legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary.getOres(ore));
        }
        return out;
    }

    /** The handler of one machine: lists all of its manager's recipes (JEI indexes their slots for the item and fluid lookups). */
    abstract static class Machine extends TemplateRecipeHandler {
        final String machine;
        private final String title;

        Machine(String machine, String title) {
            this.machine = machine;
            this.title = title;
        }

        /** Adds the recipe {@code r} of the manager's list. */
        abstract void add(Row row, Object r) throws ReflectiveOperationException;

        @Override
        public void loadCraftingRecipes(String outputId, Object... results) {
            if (!getOverlayIdentifier().equals(outputId)) return;
            List<?> all = list(machine);
            if (all == null) return;
            for (Object r : all) {
                try {
                    Row row = new Row();
                    add(row, r);
                    if (!row.outputs.isEmpty() || !row.fluidOut.isEmpty()) arecipes.add(row);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    // a recipe of another shape
                }
            }
        }

        @Override
        public String getRecipeName() {
            return title;
        }

        @Override
        public String getOverlayIdentifier() {
            return "forestry_" + machine.toLowerCase(java.util.Locale.ROOT);
        }

        @Override
        public String getGuiTexture() {
            return null;
        }

        /** One recipe: item slots and fluid slots, laid out by the machine's handler. */
        final class Row extends CachedRecipe implements NeiBridge.FluidSlots {
            final List<PositionedStack> inputs = new ArrayList<>();
            final List<PositionedStack> outputs = new ArrayList<>();
            final List<NeiBridge.Slot> fluidIn = new ArrayList<>();
            final List<NeiBridge.Slot> fluidOut = new ArrayList<>();

            void in(Object ingredient, int x, int y) {
                List<ItemStack> s = stacks(ingredient);
                if (!s.isEmpty()) inputs.add(new PositionedStack(new ArrayList<>(s), x, y, false));
            }

            /** The first output is NEI's result; further ones (a centrifuge's products) go into the extra slots the bridge reads. */
            void out(ItemStack stack, int x, int y) {
                if (stack == null) return;
                if (outputs.isEmpty()) {
                    outputs.add(new PositionedStack(stack.copy(), x, y, false));
                    return;
                }
                net.minecraft.world.item.ItemStack modern = stack.mcc$modern();
                if (!modern.isEmpty()) fluidOut.add(new NeiBridge.Slot(x, y, List.of(modern.copy())));
            }

            void fluidIn(Object liquid, int x, int y) {
                NeiBridge.Slot s = NeiBridge.fluidSlot(liquid, x, y);
                if (s != null) fluidIn.add(s);
            }

            void fluidOut(Object liquid, int x, int y) {
                NeiBridge.Slot s = NeiBridge.fluidSlot(liquid, x, y);
                if (s != null) fluidOut.add(s);
            }

            @Override
            public PositionedStack getResult() {
                return outputs.isEmpty() ? null : outputs.get(0);
            }

            @Override
            public List<PositionedStack> getIngredients() {
                return inputs;
            }

            @Override
            public List<NeiBridge.Slot> fluidInputs() {
                return fluidIn;
            }

            @Override
            public List<NeiBridge.Slot> fluidOutputs() {
                return fluidOut;
            }
        }
    }

    /** A 3x3 shaped grid of {@code ShapedRecipeCustom} (Carpenter, Fabricator), placed at x, y. */
    static void grid(Machine.Row row, Object shaped, int x, int y) throws ReflectiveOperationException {
        if (shaped == null) return;
        int width = (Integer) shaped.getClass().getMethod("getWidth").invoke(shaped);
        Object[] ingredients = (Object[]) shaped.getClass().getMethod("getIngredients").invoke(shaped);
        for (int i = 0; i < ingredients.length; i++) {
            if (ingredients[i] != null) row.in(ingredients[i], x + (i % width) * 18, y + (i / width) * 18);
        }
    }

    static final class Carpenter extends Machine {
        Carpenter() {
            super("Carpenter", "Carpenter");
        }

        @Override
        void add(Row row, Object r) throws ReflectiveOperationException {
            grid(row, get(r, "internal"), 40, 5);
            row.in(get(r, "box"), 4, 5);
            row.fluidIn(get(r, "liquid"), 4, 41);
            row.out((ItemStack) r.getClass().getMethod("getCraftingResult").invoke(r), 130, 23);
        }
    }

    static final class Fabricator extends Machine {
        Fabricator() {
            super("Fabricator", "Thermionic Fabricator");
        }

        @Override
        void add(Row row, Object r) throws ReflectiveOperationException {
            grid(row, get(r, "internal"), 40, 5);
            row.in(get(r, "plan"), 4, 5);
            row.fluidIn(get(r, "molten"), 4, 41);
            Object shaped = get(r, "internal");
            if (shaped != null) row.out((ItemStack) get(shaped, "product"), 130, 23);
        }

        /** The Fabricator's smeltings (glass, sand... melted into molten glass) are its own recipes too. */
        @Override
        public void loadCraftingRecipes(String outputId, Object... results) {
            super.loadCraftingRecipes(outputId, results);
            if (!getOverlayIdentifier().equals(outputId)) return;
            List<?> smeltings = list(machine, "smeltings");
            if (smeltings == null) return;
            for (Object s : smeltings) {
                Row row = new Row();
                row.in(get(s, "resource"), 40, 23);
                row.fluidOut(get(s, "product"), 130, 23);
                if (!row.inputs.isEmpty() && !row.fluidOut.isEmpty()) arecipes.add(row);
            }
        }
    }

    static final class Squeezer extends Machine {
        Squeezer() {
            super("Squeezer", "Squeezer");
        }

        @Override
        void add(Row row, Object r) {
            Object[] resources = (Object[]) get(r, "resources");
            if (resources != null) for (int i = 0; i < resources.length; i++) row.in(resources[i], 4 + (i % 3) * 18, 5 + (i / 3) * 18);
            row.fluidOut(get(r, "liquid"), 130, 14);
            row.out((ItemStack) get(r, "remnants"), 130, 36);
        }
    }

    static final class Centrifuge extends Machine {
        Centrifuge() {
            super("Centrifuge", "Centrifuge");
        }

        @Override
        void add(Row row, Object r) {
            row.in(get(r, "resource"), 20, 23);
            if (get(r, "products") instanceof Map<?, ?> products) {
                int i = 0;
                for (Object product : products.keySet()) {
                    if (product instanceof ItemStack s) row.out(s, 94 + (i % 3) * 18, 5 + (i / 3) * 18);
                    i++;
                }
            }
        }
    }

    static final class Fermenter extends Machine {
        Fermenter() {
            super("Fermenter", "Fermenter");
        }

        @Override
        void add(Row row, Object r) {
            row.in(get(r, "resource"), 40, 23);
            row.fluidIn(get(r, "liquid"), 4, 23);
            row.fluidOut(get(r, "output"), 130, 23);
        }
    }

    static final class Still extends Machine {
        Still() {
            super("Still", "Still");
        }

        @Override
        void add(Row row, Object r) {
            row.fluidIn(get(r, "input"), 30, 23);
            row.fluidOut(get(r, "output"), 130, 23);
        }
    }

    static final class Bottler extends Machine {
        Bottler() {
            super("Bottler", "Bottler");
        }

        @Override
        void add(Row row, Object r) {
            row.fluidIn(get(r, "input"), 4, 23);
            row.in(get(r, "can"), 40, 23);
            row.out((ItemStack) get(r, "bottled"), 130, 23);
        }
    }

    static final class Moistener extends Machine {
        Moistener() {
            super("Moistener", "Moistener");
        }

        @Override
        void add(Row row, Object r) {
            row.in(get(r, "resource"), 40, 23);
            row.out((ItemStack) get(r, "product"), 130, 23);
        }
    }
}
