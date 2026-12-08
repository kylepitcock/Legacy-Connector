package org.kylepitcock.legacyconnector.compat.nei;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_7_10.codechicken.nei.PositionedStack;
import legacyconnector.v1_7_10.codechicken.nei.api.IConfigureNEI;
import legacyconnector.v1_7_10.codechicken.nei.recipe.ICraftingHandler;
import legacyconnector.v1_7_10.codechicken.nei.recipe.IUsageHandler;
import legacyconnector.v1_7_10.codechicken.nei.recipe.TemplateRecipeHandler;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NEI -> JEI bridge, JEI-independent half: runs the {@code NEI*Config} plugins legacy mods ship (found through FML's
 * class scan, as NEI found them by name), records registered recipe handlers and hidden items, and turns a handler's
 * recipes into plain data for the JEI plugin.
 */
public final class NeiBridge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/NEI");
    private static final Map<Class<?>, ICraftingHandler> CRAFTING = new LinkedHashMap<>();
    private static final List<IUsageHandler> USAGE = new ArrayList<>();
    private static final List<ItemStack> HIDDEN = new ArrayList<>();
    private static boolean configsLoaded;

    /**
     * A slot of a legacy recipe: position in the handler's area and the modern stacks it cycles through. A fluid slot (NEI had none; the
     * layer's own handlers of fluid machines add them through {@link FluidSlots}) holds fluids and no stacks.
     */
    public record Slot(int x, int y, List<net.minecraft.world.item.ItemStack> stacks, List<net.neoforged.neoforge.fluids.FluidStack> fluids) {
        public Slot(int x, int y, List<net.minecraft.world.item.ItemStack> stacks) {
            this(x, y, stacks, List.of());
        }
    }

    /**
     * A cached recipe that also takes or gives fluids (a refinery, a squeezer). NEI drew fluids itself and had no fluid slots; JEI indexes
     * fluid ingredients, so "uses" and "recipes" of a fluid find these recipes.
     */
    public interface FluidSlots {
        List<Slot> fluidInputs();

        List<Slot> fluidOutputs();
    }

    /**
     * A fluid slot from a legacy liquid: a 1.7.10 {@code FluidStack} or a 1.4.7-1.5.2 {@code LiquidStack}; null when the liquid has no
     * fluid on the modern side.
     */
    public static Slot fluidSlot(Object legacy, int x, int y) {
        net.neoforged.neoforge.fluids.FluidStack modern = modernFluid(legacy);
        return modern.isEmpty() ? null : new Slot(x, y, List.of(), List.of(modern));
    }

    public static net.neoforged.neoforge.fluids.FluidStack modernFluid(Object legacy) {
        try {
            legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack fluid = null;
            if (legacy instanceof legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack f) fluid = f;
            else if (legacy instanceof legacyconnector.v1_6_4.net.minecraftforge.liquids.LiquidStack l) fluid = org.kylepitcock.legacyconnector.v1_6_4.bridge.Liquids164.toFluid(l);
            return fluid == null ? net.neoforged.neoforge.fluids.FluidStack.EMPTY : org.kylepitcock.legacyconnector.v1_7_10.bridge.FluidBridge.toModern(fluid);
        } catch (RuntimeException | LinkageError e) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }
    }

    /**
     * A handler's recipe, split when its result depends on which alternative of an ingredient is drawn: NEI cycled the ingredient and
     * {@code getResult()} followed it (a machine taking its tier from the frame used), while JEI cycles slots independently. One recipe
     * per distinct result, each with the alternatives that give it.
     */
    private static List<Recipe> recipesOf(TemplateRecipeHandler h, int i) {
        Recipe base = recipeOf(h, i);
        if (base.outputs().size() != 1) return List.of(base);
        for (PositionedStack ps : h.getIngredientStacks(i)) {
            if (ps == null || ps.items == null || ps.items.length < 2 || ps.items.length > 16) continue;
            ItemStack drawn = ps.item;
            List<net.minecraft.world.item.ItemStack> results = new ArrayList<>();
            List<List<net.minecraft.world.item.ItemStack>> takes = new ArrayList<>();
            try {
                for (int k = 0; k < ps.items.length; k++) {
                    ps.setPermutationToRender(k);
                    PositionedStack result = h.getResultStack(i);
                    if (result == null || result.item == null || result.items == null || result.items.length != 1) break;
                    net.minecraft.world.item.ItemStack made = result.item.mcc$modern().copy();
                    net.minecraft.world.item.ItemStack taken = ps.item.mcc$modern().copy();
                    if (made.isEmpty() || taken.isEmpty()) continue;
                    int at = 0;
                    while (at < results.size() && !net.minecraft.world.item.ItemStack.matches(results.get(at), made)) at++;
                    if (at == results.size()) {
                        results.add(made);
                        takes.add(new ArrayList<>());
                    }
                    takes.get(at).add(taken);
                }
            } finally {
                ps.item = drawn;
            }
            if (results.size() < 2) continue;
            List<Recipe> out = new ArrayList<>();
            for (int v = 0; v < results.size(); v++) {
                List<Slot> inputs = new ArrayList<>(base.inputs());
                for (int s = 0; s < inputs.size(); s++) {
                    Slot slot = inputs.get(s);
                    if (slot.x() == ps.relx && slot.y() == ps.rely) inputs.set(s, new Slot(slot.x(), slot.y(), takes.get(v)));
                }
                Slot output = base.outputs().get(0);
                out.add(new Recipe(inputs, List.of(new Slot(output.x(), output.y(), List.of(results.get(v)))), base.others(), h, i));
            }
            return out;
        }
        return List.of(base);
    }

    /** Recipe {@code i} of a handler that has loaded its recipes, as plain data (item slots, plus the fluid slots of {@link FluidSlots} recipes). */
    private static Recipe recipeOf(TemplateRecipeHandler h, int i) {
        PositionedStack result = h.getResultStack(i);
        List<Slot> inputs = slots(h.getIngredientStacks(i));
        List<Slot> outputs = slots(result == null ? List.of() : List.of(withRenderedItem(result)));
        if (i < h.arecipes.size() && h.arecipes.get(i) instanceof FluidSlots f) {
            inputs = new ArrayList<>(inputs);
            outputs = new ArrayList<>(outputs);
            for (Slot s : f.fluidInputs()) if (s != null) inputs.add(s);
            for (Slot s : f.fluidOutputs()) if (s != null) outputs.add(s);
        }
        return new Recipe(inputs, outputs, slots(h.getOtherStacks(i)), h, i);
    }

    /**
     * One recipe: its slots, plus the handler instance that loaded it and its index there, so the JEI category can run the
     * handler's own drawing ({@code drawBackground(index)}, {@code drawForeground(index)}) for it as NEI did.
     */
    public record Recipe(List<Slot> inputs, List<Slot> outputs, List<Slot> others, TemplateRecipeHandler handler,
                         int index, ResourceLocation id) {
        private Recipe(List<Slot> inputs, List<Slot> outputs, List<Slot> others, TemplateRecipeHandler handler, int index) {
            this(inputs, outputs, others, handler, index, null);
        }

        private Recipe identifiedBy(NeiRecipeIds ids) {
            return new Recipe(inputs, outputs, others, handler, index, ids.next(inputs, outputs, others));
        }
    }

    private NeiBridge() {}

    private static final List<legacyconnector.v1_7_10.codechicken.nei.api.INEIGuiHandler> GUI_HANDLERS = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void registerGuiHandler(legacyconnector.v1_7_10.codechicken.nei.api.INEIGuiHandler handler) {
        if (handler != null) GUI_HANDLERS.add(handler);
    }

    /**
     * The areas beside a legacy GUI that its mods asked NEI to keep free ({@code hideItemPanelSlot}: CoFH's side tabs opening to the right),
     * as {x, y, width, height} in screen coordinates: every item panel cell outside the GUI is asked, as NEI asked its slots.
     */
    public static List<int[]> hiddenPanelAreas(legacyconnector.v1_7_10.net.minecraft.client.gui.inventory.GuiContainer gui, int left, int width,
            int screenWidth, int screenHeight) {
        List<int[]> out = new ArrayList<>();
        if (GUI_HANDLERS.isEmpty()) return out;
        int cell = 18;
        for (int y = 0; y < screenHeight; y += cell) {
            for (int side = 0; side < 2; side++) {
                int from = side == 0 ? 0 : left + width, to = side == 0 ? left : screenWidth;
                int start = -1;
                for (int x = from; x < to + cell; x += cell) {
                    boolean hidden = x < to && hidden(gui, x, y, cell);
                    if (hidden && start < 0) start = x;
                    if (!hidden && start >= 0) {
                        out.add(new int[] {start, y, Math.min(x, to) - start, cell});
                        start = -1;
                    }
                }
            }
        }
        return out;
    }

    private static boolean hidden(legacyconnector.v1_7_10.net.minecraft.client.gui.inventory.GuiContainer gui, int x, int y, int cell) {
        for (var handler : GUI_HANDLERS) {
            try {
                if (handler.hideItemPanelSlot(gui, x, y, cell, cell)) return true;
            } catch (RuntimeException | LinkageError e) {
                GUI_HANDLERS.remove(handler);
                LOG.warn("NEI GUI handler {} failed: {}", handler.getClass().getName(), e.toString());
            }
        }
        return false;
    }

    public static synchronized void registerCraftingHandler(ICraftingHandler handler) {
        if (handler != null) CRAFTING.putIfAbsent(handler.getClass(), handler);
    }

    public static synchronized void registerUsageHandler(IUsageHandler handler) {
        if (handler != null) USAGE.add(handler);
    }

    private static final List<net.minecraft.world.item.ItemStack> HIDDEN_MODERN = new ArrayList<>();

    /** A stack hidden by a 1.12.2 NEI plugin. */
    public static synchronized void hideModern(net.minecraft.world.item.ItemStack stack) {
        if (stack != null && !stack.isEmpty()) HIDDEN_MODERN.add(stack.copy());
    }

    public static synchronized void hide(ItemStack stack) {
        if (stack != null) HIDDEN.add(stack);
    }

    /** NEI's recipe catalysts by handler id (overlay identifier or class name). */
    private static final Map<String, List<ItemStack>> CATALYSTS = new LinkedHashMap<>();

    public static synchronized void addCatalyst(String handlerId, ItemStack stack) {
        if (handlerId != null && stack != null) CATALYSTS.computeIfAbsent(handlerId, k -> new ArrayList<>()).add(stack);
    }

    public static synchronized void removeCatalyst(String handlerId, ItemStack stack) {
        List<ItemStack> list = handlerId == null || stack == null ? null : CATALYSTS.get(handlerId);
        if (list != null) list.removeIf(s -> s.getItem() == stack.getItem() && s.getItemDamage() == stack.getItemDamage());
    }

    /** The id NEI keys a handler's catalysts by: its overlay identifier, else its class name. */
    public static String handlerId(Object handler) {
        if (handler instanceof TemplateRecipeHandler t) {
            try {
                String id = t.getOverlayIdentifier();
                if (id != null) return id;
            } catch (RuntimeException | LinkageError e) {
                // no overlay id
            }
        }
        return handler == null ? null : handler.getClass().getName();
    }

    /** Runs every NEI*Config plugin once (client only, after legacy loading). */
    public static synchronized void loadConfigs() {
        if (configsLoaded) return;
        configsLoaded = true;
        fillItemList();
        legacyconnector.v1_7_10.codechicken.nei.recipe.FurnaceRecipeHandler.mcc$findFuels();
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        int n = 0;
        for (var file : ModList.get().getModFiles()) {
            for (var data : file.getFile().getScanResult().getClasses()) {
                String name = data.clazz().getClassName();
                String simple = name.substring(name.lastIndexOf('.') + 1);
                if (!simple.startsWith("NEI") || !simple.endsWith("Config")) continue;
                try {
                    Class<?> cls = Class.forName(name, true, loader);
                    if (legacyconnector.v1_12_2.codechicken.nei.api.IConfigureNEI.class.isAssignableFrom(cls)) {
                        var c12 = cls.getDeclaredConstructor();
                        c12.setAccessible(true);
                        ((legacyconnector.v1_12_2.codechicken.nei.api.IConfigureNEI) c12.newInstance()).loadConfig();
                        n++;
                        continue;
                    }
                    if (!IConfigureNEI.class.isAssignableFrom(cls)) continue;
                    var ctor = cls.getDeclaredConstructor();
                    ctor.setAccessible(true);
                    ((IConfigureNEI) ctor.newInstance()).loadConfig();
                    n++;
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    LOG.warn("NEI plugin {} failed: {}", name, e.toString());
                }
            }
        }
        org.kylepitcock.legacyconnector.compat.mods.buildcraft.AssemblyTableNei.register();
        org.kylepitcock.legacyconnector.compat.mods.buildcraft.RefineryNei.register();
        org.kylepitcock.legacyconnector.compat.mods.forestry.ForestryNei.register();
        org.kylepitcock.legacyconnector.compat.mods.railcraft.RailcraftNei.register();
        org.kylepitcock.legacyconnector.compat.mods.redpower.RedPowerNei.register();
        org.kylepitcock.legacyconnector.compat.mods.appliedenergistics.AppliedEnergisticsNei.register();
        LOG.info("Ran {} NEI plugin(s): {} recipe handler(s), {} hidden item(s)", n, CRAFTING.size(), HIDDEN.size());
    }

    /**
     * Logs what JEI would get (server self test with {@code -Dlegacyconnector.neiDump}): per handler its recipe count, how many take or give
     * fluids and its first recipe, plus the legacy crafting stations (catalysts of the crafting category).
     */
    public static void dump() {
        try {
            loadConfigs();
            for (TemplateRecipeHandler h : templateHandlers()) {
                List<Recipe> all = recipes(h);
                int fluids = 0;
                for (Recipe r : all) {
                    boolean f = false;
                    for (Slot s : r.inputs()) f |= !s.fluids().isEmpty();
                    for (Slot s : r.outputs()) f |= !s.fluids().isEmpty();
                    if (f) fluids++;
                }
                String first = all.isEmpty() ? "-" : describe(all.get(0).inputs()) + " -> " + describe(all.get(0).outputs());
                List<String> catalysts = new ArrayList<>();
                for (ItemStack s : CATALYSTS.getOrDefault(handlerId(h), List.of())) catalysts.add(String.valueOf(s.mcc$modern()));
                LOG.info("NEI DUMP {} ({}): {} recipe(s), {} with fluids, catalysts {}, first {}", h.getRecipeName(), h.getClass().getSimpleName(),
                        all.size(), fluids, catalysts, first);
            }
            LOG.info("NEI DUMP crafting stations: {}", org.kylepitcock.legacyconnector.v1_7_10.bridge.CraftingStations.find(
                    legacyconnector.v1_7_10.codechicken.nei.ItemList.items));
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("NEI DUMP failed", e);
        }
    }

    private static String describe(List<Slot> slots) {
        List<String> out = new ArrayList<>();
        for (Slot s : slots) {
            if (!s.stacks().isEmpty()) out.add(String.valueOf(s.stacks().get(0)));
            else if (!s.fluids().isEmpty()) out.add(net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(s.fluids().get(0).getFluid()) + " " + s.fluids().get(0).getAmount() + "mB");
        }
        return out.toString();
    }

    /** NEI's {@code ItemList.items}: a stack per registered item and subtype (handlers look for fuels and ingredients in it). */
    private static void fillItemList() {
        List<ItemStack> all = new ArrayList<>();
        try {
            for (Object o : org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge.legacyRegistry()) {
                if (!(o instanceof legacyconnector.v1_7_10.net.minecraft.item.Item item)) continue;
                try {
                    List<ItemStack> subs = new ArrayList<>();
                    if (item.getHasSubtypes()) item.getSubItems(item, null, subs);
                    if (subs.isEmpty()) subs.add(new ItemStack(item, 1, 0));
                    all.addAll(subs);
                } catch (RuntimeException | LinkageError e) {
                    // an item that cannot list its subtypes
                }
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Could not list the items for NEI's ItemList: {}", e.toString());
        }
        legacyconnector.v1_7_10.codechicken.nei.ItemList.items = all;
    }

    public static synchronized List<TemplateRecipeHandler> templateHandlers() {
        List<TemplateRecipeHandler> out = new ArrayList<>();
        for (ICraftingHandler h : CRAFTING.values()) if (h instanceof TemplateRecipeHandler t) out.add(t);
        return out;
    }

    public static synchronized List<net.minecraft.world.item.ItemStack> hiddenItems() {
        List<net.minecraft.world.item.ItemStack> out = new ArrayList<>();
        for (var s : HIDDEN_MODERN) out.add(s.copy());
        for (ItemStack s : HIDDEN) {
            try {
                net.minecraft.world.item.ItemStack m = s.mcc$modern();
                if (!m.isEmpty()) out.add(m.copy());
            } catch (RuntimeException e) {
                // unregistered item
            }
        }
        return out;
    }

    /**
     * All recipes a handler lists for its own recipe ids (NEI's "show all recipes of this type"): its overlay id, plus the ids of
     * the transfer rectangles of its machine GUI, which is where handlers that extend the shaped handler (Traincraft's workbench,
     * assembly table, open hearth furnace) keep theirs. "fuel" lists burn times, not recipes.
     */
    public static List<Recipe> recipes(TemplateRecipeHandler handler) {
        List<Recipe> out = new ArrayList<>();
        java.util.LinkedHashMap<String, Object[]> ids = new java.util.LinkedHashMap<>();
        String overlay = handler.getOverlayIdentifier();
        if (overlay != null) ids.put(overlay, new Object[0]);
        try {
            for (var rect : handler.transferRects) {
                String id = rect.mcc$outputId();
                if (id != null && !"fuel".equals(id)) ids.putIfAbsent(id, rect.mcc$results() == null ? new Object[0] : rect.mcc$results());
            }
        } catch (RuntimeException | LinkageError e) {
            // a handler whose transfer rectangles cannot be read lists only its overlay id
        }
        NeiRecipeIds recipeIds = new NeiRecipeIds(handler.getClass());
        for (var id : ids.entrySet()) {
            try {
                TemplateRecipeHandler h = handler.newInstance();
                h.loadCraftingRecipes(id.getKey(), id.getValue());
                for (int i = 0; i < h.numRecipes(); i++) {
                    try {
                        for (Recipe r : recipesOf(h, i)) out.add(promote(handler, r).identifiedBy(recipeIds));
                    } catch (RuntimeException | LinkageError e) {
                        // skip a broken recipe
                    }
                }
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("NEI handler {} could not list its recipes for \"{}\": {}", handler.getClass().getName(), id.getKey(), e.toString());
            }
        }
        return out;
    }

    /**
     * A handler's getResult() may adjust the stack it shows ({@code PositionedStack.item}, the permutation drawn) without touching
     * {@code items}, as a recipe whose output depends on its ingredients does (Thermal's machine crafting sets the machine's Level from the frame).
     * A single-stack result takes the drawn stack, so JEI shows what NEI drew.
     */
    private static PositionedStack withRenderedItem(PositionedStack ps) {
        if (ps == null || ps.item == null || ps.items == null || ps.items.length != 1) return ps;
        PositionedStack copy = new PositionedStack(new ItemStack[] {ps.item}, ps.relx, ps.rely, false);
        return copy;
    }

    private static List<Slot> slots(List<PositionedStack> stacks) {
        List<Slot> out = new ArrayList<>();
        if (stacks == null) return out;
        for (PositionedStack ps : stacks) {
            if (ps == null) continue;
            List<net.minecraft.world.item.ItemStack> modern = new ArrayList<>();
            for (ItemStack s : ps.items) {
                if (s == null) continue;
                net.minecraft.world.item.ItemStack m = s.mcc$modern();
                if (!m.isEmpty()) modern.add(m.copy());
            }
            if (!modern.isEmpty()) out.add(new Slot(ps.relx, ps.rely, modern));
        }
        return out;
    }

    /** The lookups {@link #promote} asks, unpromoted, by handler class, direction and item. */
    private static final Map<String, List<Recipe>> RAW_LOOKUPS = new java.util.concurrent.ConcurrentHashMap<>();

    private static List<Recipe> rawLookup(TemplateRecipeHandler handler, net.minecraft.world.item.ItemStack stack, boolean usage) {
        String key = handler.getClass().getName() + (usage ? "|use|" : "|make|") + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())
                + "|" + stack.getOrDefault(org.kylepitcock.legacyconnector.core.data.CompatComponents.legacyMeta(), 0);
        List<Recipe> cached = RAW_LOOKUPS.get(key);
        if (cached != null) return cached;
        List<Recipe> out = new ArrayList<>();
        try {
            TemplateRecipeHandler h = handler.newInstance();
            if (usage) h.loadUsageRecipes("item", ItemStack.mcc$wrap(stack));
            else h.loadCraftingRecipes("item", ItemStack.mcc$wrap(stack));
            for (int i = 0; i < h.numRecipes(); i++) {
                try {
                    PositionedStack result = h.getResultStack(i);
                    out.add(new Recipe(slots(h.getIngredientStacks(i)), slots(result == null ? List.of() : List.of(result)), List.of(), h, i));
                } catch (RuntimeException | LinkageError e) {
                    // skip a broken recipe
                }
            }
        } catch (RuntimeException | LinkageError e) {
            // a handler that cannot answer for this item
        }
        RAW_LOOKUPS.put(key, out);
        return out;
    }

    private static String signature(Recipe r) {
        StringBuilder sb = new StringBuilder();
        for (Slot s : r.inputs()) sb.append(slotKey(s)).append(',');
        sb.append("->");
        for (Slot s : r.outputs()) sb.append(slotKey(s)).append(',');
        return sb.toString();
    }

    /**
     * The recipes of a handler's item lookup that JEI would not show anyway: JEI already lists the recipes registered with the category
     * for a focus (by its inputs or outputs), so a lookup result equal to one of them is dropped, or the recipe appears twice.
     */
    public static List<Recipe> withoutRegistered(List<Recipe> looked, List<Recipe> registered, net.minecraft.world.item.ItemStack focus, boolean usage) {
        if (registered.isEmpty() || looked.isEmpty()) return looked;
        Map<String, List<Recipe>> bySignature = new java.util.HashMap<>();
        for (Recipe r : registered) {
            if (r.inputs().isEmpty() && r.outputs().isEmpty()) continue;
            bySignature.computeIfAbsent(signature(r), k -> new ArrayList<>()).add(r);
        }
        List<Recipe> out = new ArrayList<>();
        for (Recipe r : looked) {
            boolean listed = false;
            if (!r.inputs().isEmpty() || !r.outputs().isEmpty()) {
                for (Recipe known : bySignature.getOrDefault(signature(r), List.of())) {
                    if (listsStack(usage ? known.inputs() : known.outputs(), focus)) {
                        listed = true;
                        break;
                    }
                }
            }
            if (!listed) out.add(r);
        }
        return out;
    }

    private static boolean listsStack(List<Slot> slots, net.minecraft.world.item.ItemStack focus) {
        for (Slot s : slots) for (var st : s.stacks()) if (st.getItem() == focus.getItem() && st.getOrDefault(org.kylepitcock.legacyconnector.core.data.CompatComponents.legacyMeta(), 0).equals(focus.getOrDefault(org.kylepitcock.legacyconnector.core.data.CompatComponents.legacyMeta(), 0))) return true;
        return false;
    }

    private static String slotKey(Slot s) {
        if (s.stacks().isEmpty()) {
            return s.fluids().isEmpty() ? "-" : net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(s.fluids().get(0).getFluid()) + "x" + s.fluids().get(0).getAmount();
        }
        var first = s.stacks().get(0);
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(first.getItem()) + "@" + first.getOrDefault(org.kylepitcock.legacyconnector.core.data.CompatComponents.legacyMeta(), 0) + "x" + first.getCount();
    }

    /**
     * NEI's "other stacks" hold different things: what a machine merely needs or shows (a furnace's fuel, a catalyst), a recipe's further
     * ingredients (the second input of a two-input machine) and its further products (a pulverizer's by-product). A slot is an input exactly
     * when the handler's own usage lookup for that item finds this recipe, and an output when its crafting lookup does, which are the tests
     * NEI's "show uses" and "show recipes" applied. The rest stays in {@code others}, which JEI draws without indexing it: as catalysts they
     * put the recipes that make a by-product under its "uses".
     */
    private static Recipe promote(TemplateRecipeHandler handler, Recipe r) {
        if (r.others().isEmpty() || r.outputs().isEmpty() && r.inputs().isEmpty()) return r;
        String signature = signature(r);
        List<Slot> inputs = new ArrayList<>(r.inputs());
        List<Slot> outputs = new ArrayList<>(r.outputs());
        List<Slot> others = new ArrayList<>();
        for (Slot s : r.others()) {
            if (s.stacks().isEmpty()) others.add(s);
            else if (finds(handler, s.stacks().get(0), true, signature)) inputs.add(s);
            else if (finds(handler, s.stacks().get(0), false, signature)) outputs.add(s);
            else others.add(s);
        }
        return others.size() == r.others().size() ? r : new Recipe(inputs, outputs, others, r.handler(), r.index());
    }

    private static boolean finds(TemplateRecipeHandler handler, net.minecraft.world.item.ItemStack stack, boolean usage, String signature) {
        try {
            for (Recipe u : rawLookup(handler, stack, usage)) {
                if (!u.inputs().isEmpty() && signature(u).equals(signature)) return true;
            }
        } catch (RuntimeException | LinkageError e) {
            // not decidable: it stays what it was
        }
        return false;
    }

    private static final Map<String, List<Recipe>> LOOKUPS =new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The recipes a handler shows for one item, as NEI asked on a recipe/usage lookup: {@code loadCraftingRecipes("item", stack)}
     * (what makes the item) or {@code loadUsageRecipes("item", stack)} (what uses it). Handlers without a recipe list of their
     * own, such as Chisel's, only answer these. Results are cached per handler, item and direction.
     */
    public static List<Recipe> lookup(TemplateRecipeHandler handler, net.minecraft.world.item.ItemStack stack, boolean usage) {
        if (stack == null || stack.isEmpty()) return List.of();
        String key = handler.getClass().getName() + (usage ? "|use|" : "|make|") + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())
                + "|" + stack.getOrDefault(org.kylepitcock.legacyconnector.core.data.CompatComponents.legacyMeta(), 0);
        List<Recipe> cached = LOOKUPS.get(key);
        if (cached != null) return cached;
        List<Recipe> out = new ArrayList<>();
        try {
            ItemStack legacy = ItemStack.mcc$wrap(stack);
            TemplateRecipeHandler h = handler.newInstance();
                        if (usage) h.loadUsageRecipes("item", legacy);
            else h.loadCraftingRecipes("item", legacy);
            NeiRecipeIds recipeIds = new NeiRecipeIds(handler.getClass());
            for (int i = 0; i < h.numRecipes(); i++) {
                try {
                    for (Recipe r : recipesOf(h, i)) out.add(promote(handler, r).identifiedBy(recipeIds));
                } catch (RuntimeException | LinkageError e) {
                    // skip a broken recipe
                }
            }
        } catch (RuntimeException | LinkageError e) {
            // a handler that cannot answer for this item has no recipes for it
        }
        LOOKUPS.put(key, out);
        return out;
    }

    private static final Map<String, List<Recipe>> FLUID_LOOKUPS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * NEI's lookup of a FLUID ({@code loadCraftingRecipes("liquid", FluidStack)} / {@code loadUsageRecipes("liquid", FluidStack)}), which fluid machines'
     * handlers (Thermal Expansion's transposer, crucible...) answer: JEI asks it when the focus is a fluid, so "uses" of a fluid find them.
     */
    public static List<Recipe> lookupFluid(TemplateRecipeHandler handler, net.neoforged.neoforge.fluids.FluidStack fluid, boolean usage) {
        if (fluid == null || fluid.isEmpty()) return List.of();
        String key = handler.getClass().getName() + (usage ? "|use|" : "|make|") + net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid.getFluid());
        List<Recipe> cached = FLUID_LOOKUPS.get(key);
        if (cached != null) return cached;
        List<Recipe> out = new ArrayList<>();
        try {
            var legacyFluid = org.kylepitcock.legacyconnector.v1_7_10.bridge.FluidBridge.legacyOf(fluid.getFluid());
            if (legacyFluid != null) {
                legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack legacy = new legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack(legacyFluid, 1000);
                TemplateRecipeHandler h = handler.newInstance();
                if (usage) h.loadUsageRecipes("liquid", legacy);
                else h.loadCraftingRecipes("liquid", legacy);
                NeiRecipeIds recipeIds = new NeiRecipeIds(handler.getClass());
                for (int i = 0; i < h.numRecipes(); i++) {
                    try {
                        for (Recipe r : recipesOf(h, i)) out.add(promote(handler, r).identifiedBy(recipeIds));
                    } catch (RuntimeException | LinkageError e) {
                        // skip a broken recipe
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            // a handler that does not answer fluid lookups has no recipes for it
        }
        FLUID_LOOKUPS.put(key, out);
        return out;
    }

    // ------------------------------------------------------------------ how a handler is presented (JEI category)

    /**
     * What a handler's JEI category shows: the namespace of the mod it belongs to (JEI names the category's mod after its
     * recipe type's namespace), its title and the machines that run its recipes (the category's icon and catalysts, may be
     * empty).
     */
    public record Presentation(String namespace, String title, List<net.minecraft.world.item.ItemStack> catalysts) {}

    private static final java.util.Set<String> STOP_WORDS = java.util.Set.of("recipe", "recipes", "handler", "nei", "the", "of", "and", "for",
            "with", "shaped", "shapeless", "usage", "usages", "uses", "tile", "item", "items", "block", "blocks", "name", "gui", "custom", "mod", "template");
    /** Words of machine names: of two blocks sharing a word with the title ("Arcane Stone", "Arcane Worktable"), the machine wins. */
    private static final java.util.Set<String> MACHINE_WORDS = java.util.Set.of("table", "worktable", "workbench", "bench", "altar", "furnace",
            "machine", "crafter", "station", "press", "grinder", "crusher", "smelter", "forge", "anvil", "crucible", "infuser", "assembler",
            "extractor", "compressor", "macerator", "centrifuge", "mixer", "oven", "kiln", "cauldron", "matrix", "pedestal", "fabricator", "engineering");
    /** Legacy stacks of each namespace that may be a handler's machine (blocks first), built once from NEI's item list. */
    private static Map<String, List<Candidate>> candidates;

    private record Candidate(net.minecraft.world.item.ItemStack stack, java.util.Set<String> words, boolean block) {}

    /**
     * The mod, title and machines of a handler. Machines: what the mod registered as the handler's catalysts (NEI's
     * {@code API.addRecipeCatalyst}); else the block or item of the mod whose name best matches the handler's title and class name
     * ("Crucible" for the crucible handler); else the vanilla machine of vanilla recipe ids (crafting table, furnace, brewing stand).
     * The mod: the one whose classes the handler is in, else the machine's, else the one most of its recipes' results are from.
     */
    public static synchronized Presentation present(TemplateRecipeHandler handler, List<Recipe> recipes) {
        String title = title(handler);
        String owner = ownerNamespace(handler.getClass());
        List<net.minecraft.world.item.ItemStack> catalysts = new ArrayList<>();
        java.util.LinkedHashSet<String> ids = new java.util.LinkedHashSet<>();
        ids.add(handlerId(handler));
        ids.add(handler.getClass().getName());
        for (String id : ids) {
            for (ItemStack s : CATALYSTS.getOrDefault(id, List.of())) {
                try {
                    net.minecraft.world.item.ItemStack m = s.mcc$modern();
                    if (!m.isEmpty()) catalysts.add(m.copyWithCount(1));
                } catch (RuntimeException | LinkageError e) {
                    // an unregistered catalyst
                }
            }
        }
        String resultNamespace = commonResultNamespace(recipes);
        if (catalysts.isEmpty()) {
            java.util.LinkedHashSet<String> namespaces = new java.util.LinkedHashSet<>();
            if (owner != null) namespaces.add(owner);
            // a jar with several mods (Thermal Expansion: core items, factory machines, energy, transport) keeps its machines in a sibling mod
            namespaces.addAll(siblingNamespaces(handler.getClass(), owner));
            if (resultNamespace != null && !resultNamespace.equals("minecraft")) namespaces.add(resultNamespace);
            net.minecraft.world.item.ItemStack match = bestMatch(namespaces, title, handler.getClass().getSimpleName());
            if (match != null) catalysts.add(match);
        }
        if (catalysts.isEmpty()) {
            String id = handlerId(handler);
            net.minecraft.world.item.Item vanilla = "crafting".equals(id) ? net.minecraft.world.item.Items.CRAFTING_TABLE
                    : "smelting".equals(id) || "fuel".equals(id) ? net.minecraft.world.item.Items.FURNACE
                    : "brewing".equals(id) ? net.minecraft.world.item.Items.BREWING_STAND : null;
            if (vanilla != null) catalysts.add(new net.minecraft.world.item.ItemStack(vanilla));
        }
        // the machine's mod first: an NEI addon's handlers (Thaumcraft NEI Plugin) show the recipes of the mod whose machine runs them
        String namespace = null;
        if (!catalysts.isEmpty()) {
            String ns = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(catalysts.get(0).getItem()).getNamespace();
            if (!ns.equals("minecraft")) namespace = ns;
        }
        if (namespace == null) namespace = owner;
        if (namespace == null) namespace = resultNamespace != null && !resultNamespace.equals("minecraft") ? resultNamespace : "legacyconnector";
        return new Presentation(namespace, title, catalysts);
    }

    /** The handler's {@code getRecipeName()}, translated when it is a translation key; the class name when it has none. */
    private static String title(TemplateRecipeHandler handler) {
        String title;
        try {
            title = handler.getRecipeName();
        } catch (RuntimeException | LinkageError e) {
            title = null;
        }
        if (title != null && !title.isBlank() && title.indexOf(' ') < 0 && title.indexOf('.') > 0) {
            try {
                if (legacyconnector.v1_7_10.net.minecraft.util.StatCollector.canTranslate(title)) {
                    title = legacyconnector.v1_7_10.net.minecraft.util.StatCollector.translateToLocal(title);
                } else if (net.minecraft.client.resources.language.I18n.exists(title)) {
                    title = net.minecraft.client.resources.language.I18n.get(title);
                }
            } catch (RuntimeException | LinkageError e) {
                // keep the key
            }
        }
        if (title == null || title.isBlank()) {
            title = String.join(" ", words(handler.getClass().getSimpleName(), false));
            if (title.isEmpty()) title = handler.getClass().getSimpleName();
        }
        return title;
    }

    /**
     * The namespace of the legacy mod whose classes a class is in: of the mods in the same jar, the one whose main class shares
     * the longest package prefix with it.
     */
    private static String ownerNamespace(Class<?> type) {
        try {
            String best = null;
            int bestLength = -1;
            for (var c : legacyconnector.v1_7_10.cpw.mods.fml.common.Loader.instance().getActiveModList()) {
                Object mod = c.getMod();
                if (mod == null || c.getModId() == null) continue;
                Class<?> modType = mod.getClass();
                boolean sameJar = type.getModule().isNamed() ? modType.getModule() == type.getModule() : modType.getClassLoader() == type.getClassLoader();
                if (!sameJar) continue;
                int length = commonPrefix(type.getName(), modType.getName());
                if (length > bestLength) {
                    bestLength = length;
                    best = c.getModId();
                }
            }
            return best == null ? null : org.kylepitcock.legacyconnector.core.Ids.namespace(best);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The namespaces of the other legacy mods in the jar a class is in, nearest package first (the machine of a handler may be in any of them). */
    private static List<String> siblingNamespaces(Class<?> type, String owner) {
        List<String> out = new ArrayList<>();
        try {
            record Hit(String ns, int length) {}
            List<Hit> hits = new ArrayList<>();
            for (var c : legacyconnector.v1_7_10.cpw.mods.fml.common.Loader.instance().getActiveModList()) {
                Object mod = c.getMod();
                if (mod == null || c.getModId() == null) continue;
                Class<?> modType = mod.getClass();
                boolean sameJar = type.getModule().isNamed() ? modType.getModule() == type.getModule() : modType.getClassLoader() == type.getClassLoader();
                if (!sameJar) continue;
                String ns = org.kylepitcock.legacyconnector.core.Ids.namespace(c.getModId());
                if (!ns.equals(owner)) hits.add(new Hit(ns, commonPrefix(type.getName(), modType.getName())));
            }
            hits.sort((a, b) -> Integer.compare(b.length(), a.length()));
            for (Hit h : hits) if (!out.contains(h.ns())) out.add(h.ns());
        } catch (RuntimeException | LinkageError e) {
            // only the owner's namespace is searched
        }
        return out;
    }

    private static int commonPrefix(String a, String b) {
        int n = Math.min(a.length(), b.length()), i = 0;
        while (i < n && a.charAt(i) == b.charAt(i)) i++;
        return i;
    }

    /** The namespace most of a handler's results (first 50 recipes) are from. */
    private static String commonResultNamespace(List<Recipe> recipes) {
        Map<String, Integer> counts = new java.util.HashMap<>();
        for (int i = 0; i < recipes.size() && i < 50; i++) {
            for (Slot s : recipes.get(i).outputs()) {
                if (s.stacks().isEmpty()) continue;
                counts.merge(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.stacks().get(0).getItem()).getNamespace(), 1, Integer::sum);
            }
        }
        return counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    /**
     * The mod's stack whose name best matches a handler: shared significant words with the title count most, with the class
     * name less, words of the name that match neither count against it, a block wins a tie. Null without a shared word.
     */
    private static net.minecraft.world.item.ItemStack bestMatch(java.util.Collection<String> namespaces, String title, String className) {
        if (namespaces.isEmpty()) return null;
        java.util.Set<String> titleWords = new java.util.HashSet<>(words(title, true));
        java.util.Set<String> classWords = new java.util.HashSet<>(words(className, true));
        if (titleWords.isEmpty() && classWords.isEmpty()) return null;
        Map<String, List<Candidate>> all = candidates();
        for (String ns : namespaces) {
            Candidate best = null;
            int bestScore = 0;
            for (Candidate c : all.getOrDefault(ns, List.of())) {
                int score = 0, shared = 0;
                for (String w : c.words()) {
                    if (titleWords.contains(w)) {
                        score += 10;
                        shared++;
                    } else if (classWords.contains(w)) {
                        score += 4;
                        shared++;
                    } else {
                        score -= 2;
                    }
                }
                if (shared == 0) continue;
                if (c.words().equals(titleWords)) score += 100;
                if (c.block()) score += 1;
                for (String w : c.words()) if (MACHINE_WORDS.contains(w)) score += 3;
                if (score > bestScore) {
                    bestScore = score;
                    best = c;
                }
            }
            if (best != null) return best.stack().copyWithCount(1);
        }
        return null;
    }

    private static Map<String, List<Candidate>> candidates() {
        if (candidates != null) return candidates;
        Map<String, List<Candidate>> out = new java.util.HashMap<>();
        List<ItemStack> items = legacyconnector.v1_7_10.codechicken.nei.ItemList.items;
        if (items != null) {
            for (ItemStack s : items) {
                try {
                    net.minecraft.world.item.ItemStack m = s.mcc$modern();
                    if (m.isEmpty()) continue;
                    net.minecraft.resources.ResourceLocation key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(m.getItem());
                    java.util.Set<String> words = new java.util.LinkedHashSet<>();
                    String name = null;
                    try {
                        name = s.getDisplayName();
                    } catch (RuntimeException | LinkageError e) {
                        // nameless subtype
                    }
                    if (name != null && !name.isBlank() && !name.contains(".name")) words.addAll(words(name.replaceAll("§.", ""), true));
                    else words.addAll(words(key.getPath(), true));
                    if (words.isEmpty()) continue;
                    boolean block = s.getItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
                    out.computeIfAbsent(key.getNamespace(), k -> new ArrayList<>()).add(new Candidate(m.copyWithCount(1), words, block));
                } catch (RuntimeException | LinkageError e) {
                    // an item that cannot be converted
                }
            }
        }
        candidates = out;
        return out;
    }

    /** Lower-case words of a name ({@code "ArcaneWorkbenchHandler"}, {@code "arcane_workbench"}); without filler words if asked. */
    private static List<String> words(String text, boolean significantOnly) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String w : text.replaceAll("([a-z0-9])([A-Z])", "$1 $2").split("[^A-Za-z0-9]+")) {
            String lw = w.toLowerCase(java.util.Locale.ROOT);
            if (lw.isEmpty()) continue;
            if (significantOnly && (lw.length() < 3 || STOP_WORDS.contains(lw))) continue;
            if (!significantOnly && (lw.equals("nei") || lw.equals("handler") || lw.equals("recipe"))) continue;
            out.add(lw);
        }
        return out;
    }
}
