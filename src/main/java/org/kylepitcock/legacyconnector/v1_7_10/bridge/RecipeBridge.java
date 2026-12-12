package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.CraftingManager;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.FurnaceRecipes;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.IRecipe;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.ShapedRecipes;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.ShapelessRecipes;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.ShapedOreRecipe;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.ShapelessOreRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import org.kylepitcock.legacyconnector.core.data.CompatComponents;
import org.kylepitcock.legacyconnector.v1_7_10.LegacyModContainer1710;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Legacy code-registered recipes become ordinary data-pack recipes, generated into the compatibility data pack
 * every time data packs (re)load. Ingredient translation:
 * <ul>
 *     <li>item/block with wildcard metadata -> every flattened variant of it;</li>
 *     <li>specific metadata -> the flattened variant (or a component ingredient for unflattened metadata);</li>
 *     <li>ore dictionary name -> the equivalent item tag (see {@link OreDictBridge}).</li>
 * </ul>
 * Each recipe gets a stable id, {@code <mod>:<kind>/<output item>} ({@code ic2:shaped/macerator}, {@code _2}... for further recipes
 * of the same output), so data packs and KubeJS can replace or remove it. A recipe that left the legacy registries (MineTweaker's
 * {@code recipes.remove}, {@code furnace.remove}, mods editing the lists) is left out the next time the pack is generated.
 */
public final class RecipeBridge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Recipes");
    private static final Gson GSON = new Gson();

    private sealed interface Spec permits Shaped, Shapeless, Smelting, Custom {}

    // source: the IRecipe in the legacy crafting list, or the input key in the legacy smelting list; the recipe lives while it is listed.
    private record Shaped(String owner, Object source, ItemStack output, List<String> pattern, Map<Character, Object> key, int live) implements Spec {
        Shaped(String owner, Object source, ItemStack output, List<String> pattern, Map<Character, Object> key) {
            this(owner, source, output, pattern, key, -1);
        }
    }

    private record Shapeless(String owner, Object source, ItemStack output, List<Object> inputs) implements Spec {}

    private record Smelting(String owner, Object source, ItemStack input, ItemStack output, float xp) implements Spec {}

    /** A custom legacy IRecipe, kept as the object itself and named by its index in {@link #CUSTOM}. */
    private record Custom(String owner, Object source, int index) implements Spec {}

    private static final List<IRecipe> CUSTOM = new ArrayList<>();

    private static final List<Spec> RECIPES = new ArrayList<>();
    private static final Set<String> TAG_NAMES = new LinkedHashSet<>();
    /** The id each live recipe got in the last generated pack, by source (replaced as a whole on every generation). */
    private static volatile Map<Object, ResourceLocation> idOf = Map.of();
    /** The JSON generated for each id in the last pack, to tell a recipe a data pack or KubeJS changed from the translation. */
    private static volatile Map<ResourceLocation, JsonObject> jsonOf = Map.of();
    /** {@link #state()} as the last generation saw it. */
    private static long generatedState;

    private RecipeBridge() {}

    private static void dropRecorded(Spec spec, String why) {
        switch (spec) {
            case Shaped s -> dropped(s.owner, s.output, why);
            case Shapeless s -> dropped(s.owner, s.output, why);
            case Smelting s -> dropped(s.owner, s.output, why);
            case Custom c -> org.kylepitcock.legacyconnector.core.problems.LegacyProblems.record(org.kylepitcock.legacyconnector.core.problems.LegacyProblems.Kind.DROPPED_RECIPE, c.owner, "custom recipe #" + c.index, why);
        }
    }

    /** Records a recipe left out of the data pack (counted per mod in the problems report). */
    private static void dropped(String owner, ItemStack output, String why) {
        String subject;
        try {
            subject = output == null ? "?" : itemId(output.mcc$modern());
        } catch (RuntimeException e) {
            subject = String.valueOf(output);
        }
        org.kylepitcock.legacyconnector.core.problems.LegacyProblems.record(org.kylepitcock.legacyconnector.core.problems.LegacyProblems.Kind.DROPPED_RECIPE, owner, subject, why);
    }

    private static String owner() {
        LegacyModContainer1710 c = LegacyModContainer1710.active();
        return c == null ? "legacyconnector" : c.record().modernId;
    }

    public static synchronized IRecipe addShaped(ItemStack output, Object[] params, boolean mirrored) {
        List<String> pattern = new ArrayList<>();
        Map<Character, Object> key = new LinkedHashMap<>();
        int i = 0;
        if (params.length > 0 && params[0] instanceof String[] rows) {
            pattern.addAll(List.of(rows));
            i = 1;
        } else {
            while (i < params.length && params[i] instanceof String row) {
                pattern.add(row);
                i++;
            }
        }
        for (; i + 1 < params.length; i += 2) {
            key.put((Character) params[i], params[i + 1]);
        }
        ShapedOreRecipe recipe = new ShapedOreRecipe(output, params);
        if (output == null || pattern.isEmpty()) {
            LOG.warn("Ignoring malformed legacy shaped recipe for {}", output);
        } else {
            RECIPES.add(new Shaped(owner(), recipe, output.copy(), pattern, key));
        }
        CraftingManager.getInstance().mcc$track(recipe);
        return recipe;
    }

    public static synchronized void addShapeless(ItemStack output, Object[] params) {
        if (output == null) return;
        for (Object p : params) {
            if (p == null) {
                // an ingredient that is not there (an item of the old game that has no counterpart): 1.7.10 would have thrown at registration, the layer skips the recipe
                LOG.warn("Ignoring legacy shapeless recipe for {}: it names an item that does not exist", output);
                dropped(owner(), output, "an ingredient is an item that does not exist");
                return;
            }
        }
        ShapelessOreRecipe recipe = new ShapelessOreRecipe(output, params);
        RECIPES.add(new Shapeless(owner(), recipe, output.copy(), new ArrayList<>(List.of(params))));
        CraftingManager.getInstance().mcc$track(recipe);
    }

    /** Called by the legacy smelting list for every registration; {@code input} is the key it stored. */
    public static synchronized void addSmelting(ItemStack input, ItemStack output, float xp) {
        if (input == null || output == null) return;
        RECIPES.add(new Smelting(owner(), input, input.copy(), output.copy(), xp));
    }

    /** GameRegistry.addRecipe(IRecipe): listed in the legacy CraftingManager, which translates it. */
    public static void add(IRecipe recipe) {
        CraftingManager.getInstance().getRecipeList().add(recipe);
    }

    /** Translates a legacy recipe object into a data-pack recipe (called for everything added to the legacy list). */
    public static synchronized void addLegacyRecipe(IRecipe recipe) {
        if (recipe == null) return;
        if (recipe instanceof ShapedOreRecipe s) {
            addShapedSpec(s, s.getRecipeOutput(), s.mcc$args, overridesLogic(s, ShapedOreRecipe.class));
        } else if (recipe instanceof ShapelessOreRecipe s) {
            if (s.getRecipeOutput() != null && java.util.Arrays.stream(s.mcc$args).noneMatch(java.util.Objects::isNull)) {
                RECIPES.add(new Shapeless(owner(), s, s.getRecipeOutput().copy(), new ArrayList<>(List.of(s.mcc$args))));
            }
        } else if (recipe instanceof ShapedRecipes s) {
            int live = overridesLogic(s, ShapedRecipes.class) ? addCustom(s) : -1;
            List<String> pattern = new ArrayList<>();
            Map<Character, Object> key = new LinkedHashMap<>();
            Map<String, Character> symbols = new LinkedHashMap<>();
            for (int y = 0; y < s.recipeHeight; y++) {
                StringBuilder row = new StringBuilder();
                for (int x = 0; x < s.recipeWidth; x++) {
                    ItemStack in = s.recipeItems[x + y * s.recipeWidth];
                    if (in == null) {
                        row.append(' ');
                        continue;
                    }
                    // identity, not toString: items without a registry name all print the same (RedPower's cover and ingot made the jacketed wire ring solid, #310)
                    String id = System.identityHashCode(in.getItem()) + "@" + in.getItemDamage();
                    Character c = symbols.computeIfAbsent(id, k -> (char) ('A' + symbols.size()));
                    key.putIfAbsent(c, in);
                    row.append(c);
                }
                pattern.add(row.toString());
            }
            if (s.getRecipeOutput() != null) RECIPES.add(new Shaped(owner(), s, s.getRecipeOutput().copy(), pattern, key, live));
        } else if (recipe instanceof ShapelessRecipes s) {
            if (s.getRecipeOutput() != null) RECIPES.add(new Shapeless(owner(), s, s.getRecipeOutput().copy(), new ArrayList<Object>(s.recipeItems)));
        } else {
            // NEI recipe wrappers (Thermal Expansion's NEIRecipeWrapper) are IRecipes that make NEI's own crafting handlers skip a recipe; the
            // wrapper still delegates matching and the result to the recipe it wraps, so it crafts like it (the machine frame recipes)
            if (recipe.getClass().getName().contains(".nei.")) {
                IRecipe inner = wrapped(recipe);
                if (inner == null) return;
                if (inner instanceof ShapedOreRecipe so) {
                    addShapedSpec(recipe, so.getRecipeOutput(), so.mcc$args, true);
                    return;
                }
            }
            if (addDescribedGrid(recipe)) return;
            RECIPES.add(new Custom(owner(), recipe, CUSTOM.size()));
            CUSTOM.add(recipe);
        }
    }

    /**
     * A recipe class of a mod's own that describes its grid ({@code getWidth()}, {@code getHeight()}, {@code getIngredients()}: Forestry's
     * IDescriptiveRecipe, used for its farm blocks, machines and backpacks) is generated as a shaped recipe of that grid whose matching and
     * result stay the legacy object's, so recipe viewers show it; as an opaque custom recipe it crafted but JEI listed no recipe for its output.
     */
    private static boolean addDescribedGrid(IRecipe recipe) {
        try {
            Class<?> c = recipe.getClass();
            java.lang.reflect.Method w = c.getMethod("getWidth"), h = c.getMethod("getHeight"), g = c.getMethod("getIngredients");
            if (w.getReturnType() != int.class || h.getReturnType() != int.class || g.getReturnType() != Object[].class) return false;
            int width = (Integer) w.invoke(recipe), height = (Integer) h.invoke(recipe);
            Object[] cells = (Object[]) g.invoke(recipe);
            ItemStack output = recipe.getRecipeOutput();
            if (output == null || cells == null || width < 1 || height < 1 || width > 3 || height > 3 || cells.length < width * height) return false;
            List<String> pattern = new ArrayList<>();
            Map<Character, Object> key = new LinkedHashMap<>();
            boolean any = false;
            for (int y = 0; y < height; y++) {
                StringBuilder row = new StringBuilder();
                for (int x = 0; x < width; x++) {
                    Object in = cells[x + y * width];
                    if (in == null) {
                        row.append(' ');
                        continue;
                    }
                    char symbol = (char) ('A' + x + y * width);
                    key.put(symbol, in);
                    row.append(symbol);
                    any = true;
                }
                pattern.add(row.toString());
            }
            if (!any) return false;
            RECIPES.add(new Shaped(owner(), recipe, output.copy(), pattern, key, addCustom(recipe)));
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** True when a subclass of {@code base} supplies its own matching or result (NBT written into the result): it must stay a live legacy recipe. */
    private static boolean overridesLogic(IRecipe recipe, Class<?> base) {
        if (recipe.getClass() == base) return false;
        try {
            return recipe.getClass().getMethod("getCraftingResult", legacyconnector.v1_7_10.net.minecraft.inventory.InventoryCrafting.class).getDeclaringClass() != base
                    || recipe.getClass().getMethod("matches", legacyconnector.v1_7_10.net.minecraft.inventory.InventoryCrafting.class,
                            legacyconnector.v1_7_10.net.minecraft.world.World.class).getDeclaringClass() != base;
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    /** The recipe a recipe-viewer wrapper delegates to ({@code getWrappedRecipe()}), or null. */
    private static IRecipe wrapped(IRecipe wrapper) {
        try {
            return wrapper.getClass().getMethod("getWrappedRecipe").invoke(wrapper) instanceof IRecipe r ? r : null;
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    private static int addCustom(IRecipe recipe) {
        CUSTOM.add(recipe);
        return CUSTOM.size() - 1;
    }

    private static void addShapedSpec(IRecipe source, ItemStack output, Object[] params, boolean live) {
        List<String> pattern = new ArrayList<>();
        Map<Character, Object> key = new LinkedHashMap<>();
        int i = 0;
        if (params.length > 0 && params[0] instanceof String[] rows) {
            pattern.addAll(List.of(rows));
            i = 1;
        } else {
            while (i < params.length && params[i] instanceof String row) {
                pattern.add(row);
                i++;
            }
        }
        for (; i + 1 < params.length; i += 2) key.put((Character) params[i], params[i + 1]);
        if (output != null && !pattern.isEmpty()) RECIPES.add(new Shaped(owner(), source, output.copy(), pattern, key, live ? addCustom(source) : -1));
    }

    // ------------------------------------------------------------------ data pack generation

    /** Writes recipe JSON (and the item tags they and the ore dictionary need) into {@code out}. */
    public static synchronized void generate(Map<String, Supplier<byte[]>> out) {
        TAG_NAMES.clear();
        generatedState = state();
        Set<Object> crafting = liveCrafting();
        Map<Object, ResourceLocation> ids = new IdentityHashMap<>();
        Map<ResourceLocation, JsonObject> jsons = new java.util.HashMap<>();
        Set<String> used = new HashSet<>();
        int removed = 0;
        for (Spec spec : RECIPES) {
            try {
                Object source = switch (spec) {
                    case Shaped s -> s.source;
                    case Shapeless s -> s.source;
                    case Smelting s -> s.source;
                    case Custom c -> c.source;
                };
                if (spec instanceof Smelting ? !FurnaceRecipes.smelting().getSmeltingList().containsKey(source) : !crafting.contains(source)) {
                    removed++;
                    continue;
                }
                JsonObject json = switch (spec) {
                    case Shaped s -> shaped(s);
                    case Shapeless s -> shapeless(s);
                    case Smelting s -> smelting(s);
                    case Custom c -> custom(c);
                };
                if (json == null && spec instanceof Shaped s && s.live >= 0) {
                    // a live legacy recipe whose grid cannot be shown still crafts as an opaque legacy recipe
                    json = custom(new Custom(s.owner, s.source, s.live));
                }
                if (json == null) {
                    dropRecorded(spec, "an ingredient cannot be expressed (missing item or empty ore name)" + culprit(spec));
                    continue;
                }
                String ns = switch (spec) {
                    case Shaped s -> s.owner;
                    case Shapeless s -> s.owner;
                    case Smelting s -> s.owner;
                    case Custom c -> c.owner;
                };
                String path = uniquePath(ns, spec, used);
                byte[] bytes = GSON.toJson(json).getBytes(StandardCharsets.UTF_8);
                out.put("data/" + ns + "/recipe/" + path + ".json", () -> bytes);
                if (spec instanceof Smelting) keepModernSmelt(out, json);
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ns, path);
                ids.put(source, id);
                jsons.put(id, json);
            } catch (RuntimeException e) {
                LOG.warn("Could not translate legacy recipe {}: {}", spec, e.toString());
                dropRecorded(spec, e.toString());
            }
        }
        idOf = ids;
        jsonOf = jsons;
        if (removed > 0) LOG.info("Left out {} legacy recipe(s) removed from the legacy registries (scripts or mods)", removed);
        generateTags(out);
    }

    /** {@code <kind>/<output item path>} (the output's namespace too when it is another mod's item), unique within {@code ns}. */
    private static String uniquePath(String ns, Spec spec, Set<String> used) {
        String kind = switch (spec) {
            case Shaped s -> "shaped";
            case Shapeless s -> "shapeless";
            case Smelting s -> "smelting";
            case Custom c -> "custom";
        };
        String item = "recipe";
        try {
            ItemStack output = switch (spec) {
                case Shaped s -> s.output;
                case Shapeless s -> s.output;
                case Smelting s -> s.output;
                case Custom c -> CUSTOM.get(c.index).getRecipeOutput();
            };
            if (output != null && output.getItem() != null) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(output.mcc$modern().getItem());
                item = id.getNamespace().equals(ns) ? id.getPath() : id.getNamespace() + "/" + id.getPath();
            }
        } catch (RuntimeException | LinkageError ignored) {
            // a custom recipe whose output needs a crafting grid
        }
        String base = kind + "/" + item;
        String path = base;
        for (int n = 2; !used.add(ns + ":" + path); n++) path = base + "_" + n;
        return path;
    }

    private static Set<Object> liveCrafting() {
        Set<Object> live = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        live.addAll(CraftingManager.getInstance().mcc$snapshot());
        return live;
    }

    /**
     * A digest of the legacy crafting and smelting lists (which recipe objects they hold). It differs from the one the last
     * generation saw when recipes were added or removed since, e.g. by MineTweaker scripts that run when the server starts.
     */
    private static synchronized long state() {
        try {
            long h = RECIPES.size();
            for (Object o : CraftingManager.getInstance().mcc$snapshot()) h = h * 31 + System.identityHashCode(o);
            long smelting = 0;
            for (Object o : new ArrayList<>(FurnaceRecipes.smelting().getSmeltingList().entrySet())) {
                Map.Entry<?, ?> e = (Map.Entry<?, ?>) o;
                smelting += System.identityHashCode(e.getKey()) * 31L + System.identityHashCode(e.getValue());
            }
            return h * 31 + smelting;
        } catch (java.util.ConcurrentModificationException e) {
            return generatedState; // being edited: looked at again on the next check
        }
    }

    public static boolean changedSinceGenerate() {
        return !RECIPES.isEmpty() && state() != generatedState;
    }

    /** What now stands for a legacy recipe a data pack or KubeJS changed: {@code recipe} is null when it was removed. */
    public record Replacement(net.minecraft.world.item.crafting.Recipe<?> recipe) {}

    private static final Replacement UNCHANGED = new Replacement(null);
    private static volatile Object replacementsOwner;
    private static final Map<ResourceLocation, Replacement> REPLACEMENTS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The modern recipe that replaced this legacy recipe (or smelting input key), or null while the translation is what the
     * recipe manager holds. The legacy crafting and smelting lookups that mod crafting tables, autocrafters and machines use
     * follow it, so what a data pack or KubeJS did to a legacy recipe (remove, replace an input, change the result) applies
     * there too. Compared once per recipe and data pack reload.
     */
    public static Replacement replacementOf(Object source) {
        ResourceLocation id = idOf.get(source);
        if (id == null) return null;
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return null;
        var manager = server.getRecipeManager();
        if (replacementsOwner != manager) {
            REPLACEMENTS.clear();
            replacementsOwner = manager;
        }
        Replacement r = REPLACEMENTS.computeIfAbsent(id, k -> compare(server, k));
        return r == UNCHANGED ? null : r;
    }

    private static Replacement compare(net.minecraft.server.MinecraftServer server, ResourceLocation id) {
        var holder = server.getRecipeManager().byKey(id);
        if (holder.isEmpty()) return new Replacement(null);
        JsonObject generated = jsonOf.get(id);
        if (generated == null) return UNCHANGED;
        try {
            var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            var codec = net.minecraft.world.item.crafting.Recipe.CODEC;
            JsonElement now = codec.encodeStart(ops, holder.get().value()).getOrThrow();
            JsonElement translated = codec.encodeStart(ops, codec.parse(ops, generated).getOrThrow()).getOrThrow();
            return now.equals(translated) ? UNCHANGED : new Replacement(holder.get().value());
        } catch (RuntimeException e) {
            return UNCHANGED; // cannot tell: the legacy object keeps working as registered
        }
    }


    public static synchronized IRecipe custom(int index) {
        return index >= 0 && index < CUSTOM.size() ? CUSTOM.get(index) : null;
    }

    private static JsonObject custom(Custom c) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "legacyconnector:legacy_recipe");
        o.addProperty("index", c.index);
        return o;
    }

    private static JsonObject shaped(Shaped s) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "minecraft:crafting_shaped");
        o.addProperty("category", "misc");
        JsonArray pattern = new JsonArray();
        int width = s.pattern.stream().mapToInt(String::length).max().orElse(0);
        // 1.7.10's CraftingManager read a symbol with no key as an empty slot (AgriCraft's clipper recipe relies on it).
        for (String row : s.pattern) {
            StringBuilder padded = new StringBuilder(String.format("%-" + width + "s", row));
            for (int i = 0; i < padded.length(); i++) {
                if (padded.charAt(i) != ' ' && !s.key.containsKey(padded.charAt(i))) padded.setCharAt(i, ' ');
            }
            pattern.add(padded.toString());
        }
        o.add("pattern", pattern);
        // Legacy Forge ignored keys the pattern never uses (mods often pass one shared key list to every recipe);
        // 1.21 rejects the whole recipe, and an untranslatable unused ingredient must not sink it either.
        String used = String.join("", s.pattern);
        JsonObject key = new JsonObject();
        for (var e : s.key.entrySet()) {
            if (e.getKey() == ' ' || used.indexOf(e.getKey()) < 0) continue;
            JsonElement ing = ingredient(e.getValue());
            if (ing == null) return null;
            // the legacy object decides what a live recipe takes, so its ingredient can show the NBT the mod listed (a machine upgrade's input tier)
            if (s.live >= 0 && e.getValue() instanceof ItemStack stack) ing = withData(ing, stack);
            key.add(String.valueOf(e.getKey()), ing);
        }
        o.add("key", key);
        o.add("result", result(s.output));
        if (s.live >= 0) {
            o.addProperty("type", "legacyconnector:legacy_shaped_recipe");
            o.addProperty("index", s.live);
        }
        return o;
    }

    /** A one-item ingredient that also names the stack's NBT, for recipe viewers; other ingredient forms stay as they are. */
    private static JsonElement withData(JsonElement ingredient, ItemStack stack) {
        if (!(ingredient instanceof JsonObject one) || stack.getItem() == null) return ingredient;
        var data = stack.mcc$modern().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data == null || data.isEmpty() || !one.has("item") && !one.has("components")) return ingredient;
        JsonObject o = one.deepCopy();
        if (one.has("item")) {
            o = new JsonObject();
            o.addProperty("type", "neoforge:components");
            o.addProperty("items", one.get("item").getAsString());
            o.add("components", new JsonObject());
        }
        o.getAsJsonObject("components").addProperty("minecraft:custom_data", data.copyTag().toString());
        return o;
    }

    /** Names the first ingredient of a dropped recipe that has no JSON form, for the report. */
    private static String culprit(Spec spec) {
        try {
            java.util.Collection<?> ins = spec instanceof Shapeless s ? s.inputs : spec instanceof Shaped s ? s.key.values() : List.of();
            for (Object in : ins) {
                if (ingredient(in) != null) continue;
                if (in instanceof ItemStack st) return ": " + st.getItem() + "@" + st.getItemDamage() + " (" + (st.getItem() == null ? "no item" : st.getItem().getClass().getName()) + ")";
                return ": " + in;
            }
        } catch (RuntimeException ignored) {
        }
        return "";
    }

    private static JsonObject shapeless(Shapeless s) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "minecraft:crafting_shapeless");
        o.addProperty("category", "misc");
        JsonArray ings = new JsonArray();
        for (Object in : s.inputs) {
            JsonElement ing = ingredient(in);
            if (ing == null) return null;
            ings.add(ing);
        }
        o.add("ingredients", ings);
        o.add("result", result(s.output));
        return o;
    }

    /** Blocks the modern game smelts from a block the legacy game never smelted, and what it gets. */
    private static final Map<String, String> MODERN_ONLY_SMELTS = Map.of("minecraft:stone", "minecraft:smooth_stone", "minecraft:sandstone",
            "minecraft:smooth_sandstone", "minecraft:red_sandstone", "minecraft:smooth_red_sandstone", "minecraft:quartz_block",
            "minecraft:smooth_quartz", "minecraft:stone_bricks", "minecraft:cracked_stone_bricks", "minecraft:nether_bricks",
            "minecraft:cracked_nether_bricks");

    /**
     * A mod that gave a block its own smelting result takes the furnace for that block; where the modern game smelts it into another block (stone
     * into smooth stone, which RedPower turns into stone wafers, and smooth stone slabs are made of smooth stone) that block is cut on the
     * stonecutter instead, which no legacy mod knows.
     */
    private static void keepModernSmelt(Map<String, Supplier<byte[]>> out, JsonObject legacy) {
        JsonElement in = legacy.get("ingredient");
        if (in == null || !in.isJsonObject() || !in.getAsJsonObject().has("item")) return;
        String input = in.getAsJsonObject().get("item").getAsString();
        String modern = MODERN_ONLY_SMELTS.get(input);
        if (modern == null || String.valueOf(legacy.get("result")).contains("\"" + modern + "\"")) return;
        JsonObject cut = new JsonObject();
        cut.addProperty("type", "minecraft:stonecutting");
        cut.add("ingredient", in.deepCopy());
        JsonObject result = new JsonObject();
        result.addProperty("id", modern);
        result.addProperty("count", 1);
        cut.add("result", result);
        byte[] bytes = GSON.toJson(cut).getBytes(StandardCharsets.UTF_8);
        out.put("data/legacyconnector/recipe/stonecutting/" + modern.substring(modern.indexOf(':') + 1) + "_for_taken_smelt.json", () -> bytes);
    }

    private static JsonObject smelting(Smelting s) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "minecraft:smelting");
        o.addProperty("category", "misc");
        JsonElement ing = ingredient(s.input);
        if (ing == null) return null;
        o.add("ingredient", ing);
        o.add("result", result(s.output));
        o.addProperty("experience", s.xp);
        o.addProperty("cookingtime", 200);
        return o;
    }

    /** Ingredient JSON, or null if it cannot be expressed (recipe is then skipped with a warning). */
    static JsonElement ingredient(Object o) {
        if (o instanceof String ore) {
            TAG_NAMES.add(ore);
            JsonObject j = new JsonObject();
            j.addProperty("tag", OreDictBridge.tagFor(ore).toString());
            return j;
        }
        if (o instanceof Item item) return ingredient(new ItemStack(item, 1, OreDictionary.WILDCARD_VALUE));
        if (o instanceof Block block) return ingredient(new ItemStack(block, 1, OreDictionary.WILDCARD_VALUE));
        if (o instanceof List<?> list) {
            List<JsonElement> alternatives = new ArrayList<>();
            for (Object e : list) alternatives.add(ingredient(e));
            return org.kylepitcock.legacyconnector.core.recipe.IngredientAlternatives.of(alternatives);
        }
        if (o instanceof ItemStack stack) {
            Set<String> ids = new LinkedHashSet<>();
            int meta = stack.getItemDamage();
            Item item = stack.getItem();
            if (item == null) return null;
            if (meta == OreDictionary.WILDCARD_VALUE) {
                for (int m : metasOf(item)) ids.add(itemId(new ItemStack(item, 1, m).mcc$modern()));
            } else {
                net.minecraft.world.item.ItemStack modern = stack.mcc$modern();
                Integer extra = modern.get(CompatComponents.legacyMeta());
                if (extra != null) {
                    // An item that did not translate is air: clients refuse recipes with empty stacks (disconnect).
                    if (itemId(modern).equals("minecraft:air")) return null;
                    JsonObject j = new JsonObject();
                    j.addProperty("type", "neoforge:components");
                    j.addProperty("items", itemId(modern));
                    JsonObject comps = new JsonObject();
                    comps.addProperty("legacyconnector:legacy_meta", extra);
                    j.add("components", comps);
                    return j;
                }
                ids.add(itemId(modern));
            }
            ids.remove("minecraft:air");
            org.kylepitcock.legacyconnector.v1_6_4.bridge.VanillaReplacements.widen(ids);
            // a mod ore's deepslate variant is that ore: recipes take it
            for (String id : new ArrayList<>(ids)) {
                var ore = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
                var twin = TwinOreItems1710.twinItem(ore);
                if (twin == null) twin = org.kylepitcock.legacyconnector.core.flatten.VanillaFlattening.deepslateOreItem(ore);
                if (twin != null) ids.add(BuiltInRegistries.ITEM.getKey(twin).toString());
            }
            if (ids.isEmpty()) return null;
            if (ids.size() == 1) {
                JsonObject j = new JsonObject();
                j.addProperty("item", ids.iterator().next());
                return j;
            }
            JsonArray arr = new JsonArray();
            for (String id : ids) {
                JsonObject j = new JsonObject();
                j.addProperty("item", id);
                arr.add(j);
            }
            return arr;
        }
        return null;
    }

    private static List<Integer> metasOf(Item item) {
        if (!item.mcc$variants.isEmpty()) return new ArrayList<>(item.mcc$variants.keySet());
        if (!item.getHasSubtypes()) return List.of(0);
        List<Integer> all = new ArrayList<>();
        for (int m = 0; m < 16; m++) all.add(m);
        return all;
    }

    private static String itemId(net.minecraft.world.item.ItemStack s) {
        if (s.isEmpty() || s.is(Items.BARRIER)) return "minecraft:air";
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    private static JsonElement result(ItemStack output) {
        net.minecraft.world.item.ItemStack modern = output.mcc$modern().copy();
        if (modern.isEmpty()) throw new IllegalArgumentException("empty result");
        modern = org.kylepitcock.legacyconnector.v1_6_4.bridge.VanillaReplacements.result(modern);
        // 1.7.10 allowed a recipe to make several of an item that does not stack; the modern recipe loader rejects the whole recipe then.
        if (modern.getCount() > modern.getMaxStackSize()) modern.setCount(modern.getMaxStackSize());
        var ops = RegistryOps.create(JsonOps.INSTANCE, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        return net.minecraft.world.item.ItemStack.CODEC.encodeStart(ops, modern).getOrThrow();
    }

    /** One item tag per ore dictionary name used by legacy registrations or recipes. */
    private static void generateTags(Map<String, Supplier<byte[]>> out) {
        Map<String, Set<String>> tags = new LinkedHashMap<>();
        for (var e : OreDictionary.mcc$registrations().entrySet()) {
            Set<String> ids = tags.computeIfAbsent(e.getKey(), k -> new LinkedHashSet<>());
            for (ItemStack s : e.getValue()) {
                JsonElement ing = ingredient(s);
                collectIds(ing, ids);
            }
        }
        for (String name : TAG_NAMES) tags.computeIfAbsent(name, k -> new LinkedHashSet<>());
        Set<String> wood = BlockTagMirror.woodBlocks();
        if (!wood.isEmpty()) tags.computeIfAbsent("logWood", k -> new LinkedHashSet<>()).addAll(BlockTagMirror.itemsOf(wood));
        // leaves and saplings that no mod put in the ore dictionary: the items say what their blocks are (RedPower's rubber tree)
        Set<String> leaves = BlockTagMirror.itemsOf(BlockTagMirror.leafBlocks());
        if (!leaves.isEmpty()) tags.computeIfAbsent("treeLeaves", k -> new LinkedHashSet<>()).addAll(leaves);
        Set<String> saplings = saplingItems();
        if (!saplings.isEmpty()) tags.computeIfAbsent("treeSapling", k -> new LinkedHashSet<>()).addAll(saplings);
        CommonTags items = new CommonTags();
        CommonTags blockTags = new CommonTags();
        Set<String> oreItems = new LinkedHashSet<>();
        Map<String, Set<String>> oreNamesOf = new LinkedHashMap<>();
        for (var e : tags.entrySet()) {
            var tag = OreDictBridge.tagFor(e.getKey());
            boolean ore = tag.toString().equals("c:ores") || tag.toString().startsWith("c:ores/");
            // a deepslate ore item is in the tags of its ore
            if (ore) {
                for (var t : TwinOreItems1710.all()) {
                    if (e.getValue().contains(BuiltInRegistries.ITEM.getKey(t.base()).toString())) e.getValue().add(BuiltInRegistries.ITEM.getKey(t.item()).toString());
                }
            }
            items.add(tag.toString(), e.getValue());
            if (ore) {
                oreItems.addAll(e.getValue());
                for (String id : e.getValue()) oreNamesOf.computeIfAbsent(id, k -> new LinkedHashSet<>()).add(e.getKey());
            }
            if (BlockTagMirror.mirrored(tag)) {
                Set<String> blocks = BlockTagMirror.blocksOf(e.getValue());
                if (tag.toString().equals("minecraft:logs")) blocks.addAll(wood);
                if (!blocks.isEmpty()) blockTags.add(tag.toString(), blocks);
            }
        }
        oreGroundTags(items, blockTags, oreItems, oreNamesOf);
        items.tags().forEach((tag, ids) -> putTag(out, "item", ResourceLocation.parse(tag), ids));
        blockTags.tags().forEach((tag, ids) -> putTag(out, "block", ResourceLocation.parse(tag), ids));
    }

    /**
     * {@code c:ores} for blocks that hold several ores in one (Forestry's apatite, copper and tin are one block, so no single ore tag takes
     * it), and the ground of the ores that have a deepslate form: those are stone ores, their twins deepslate ores. Each subtype is a block
     * of its own ({@link BlockFlattening1710}), so every one is asked.
     */
    private static void oreGroundTags(CommonTags items, CommonTags blockTags, Set<String> oreItems, Map<String, Set<String>> oreNamesOf) {
        blockTags.add("c:ores", BlockTagMirror.blocksOf(oreItems));
        Set<String> stone = new LinkedHashSet<>();
        Set<String> deepslate = new LinkedHashSet<>();
        for (var t : TwinOreItems1710.all()) {
            String base = BuiltInRegistries.ITEM.getKey(t.base()).toString();
            if (!oreItems.contains(base)) continue;
            stone.add(base);
            deepslate.add(BuiltInRegistries.ITEM.getKey(t.item()).toString());
        }
        // ores that sit in softer ground (Railcraft's saltpeter in sand): the ground the ore dictionary names and the item's own name tell, as for 1.12
        Map<String, Set<String>> soft = new LinkedHashMap<>();
        for (String id : oreItems) {
            if (stone.contains(id) || deepslate.contains(id)) continue;
            var key = ResourceLocation.tryParse(id);
            if (key == null || key.getNamespace().equals("minecraft")) continue;
            List<String> texts = new ArrayList<>(oreNamesOf.getOrDefault(id, Set.of()));
            texts.add(key.getPath());
            String ground = org.kylepitcock.legacyconnector.v1_12_2.bridge.OreHost.of(texts, null);
            if (ground != null && !ground.isEmpty()) soft.computeIfAbsent(ground, k -> new LinkedHashSet<>()).add(id);
        }
        soft.forEach((ground, ids) -> {
            items.add("c:ores_in_ground/" + ground, ids);
            blockTags.add("c:ores_in_ground/" + ground, BlockTagMirror.blocksOf(ids));
        });
        items.add("c:ores_in_ground/stone", stone);
        items.add("c:ores_in_ground/deepslate", deepslate);
        blockTags.add("c:ores_in_ground/stone", BlockTagMirror.blocksOf(stone));
        blockTags.add("c:ores_in_ground/deepslate", BlockTagMirror.blocksOf(deepslate));
    }

    /**
     * The mods' sapling items: every subtype of a {@code BlockSapling}, and subtypes of other plant blocks that are named saplings (1.4.7 mods
     * keep a sapling and a flower in one plant block, told apart by the item's name only).
     */
    private static Set<String> saplingItems() {
        Set<String> out = new LinkedHashSet<>();
        for (var block : BlockBridge.modBlocks()) {
            if (!(block instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockBush)) continue;
            try {
                Item item = Item.getItemFromBlock(block);
                if (item == null) continue;
                boolean all = block instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockSapling;
                for (int meta : metasOf(item)) {
                    ItemStack stack = new ItemStack(item, 1, meta);
                    if (!all) {
                        String name;
                        try {
                            name = item.getUnlocalizedName(stack);
                        } catch (RuntimeException e) {
                            continue; // a name table that does not have this metadata
                        }
                        if (name == null || !name.toLowerCase(java.util.Locale.ROOT).contains("sapling")) continue;
                    }
                    collectIds(ingredient(stack), out);
                }
            } catch (RuntimeException | LinkageError e) {
                LOG.debug("No sapling tag for {}", block, e);
            }
        }
        out.removeIf(id -> id.startsWith("minecraft:"));
        return out;
    }

    private static void putTag(Map<String, Supplier<byte[]>> out, String kind, ResourceLocation tag, Set<String> ids) {
        JsonObject json = new JsonObject();
        json.addProperty("replace", false);
        JsonArray values = new JsonArray();
        for (String id : ids) {
            JsonObject v = new JsonObject();
            v.addProperty("id", id);
            v.addProperty("required", false);
            values.add(v);
        }
        json.add("values", values);
        byte[] bytes = GSON.toJson(json).getBytes(StandardCharsets.UTF_8);
        out.merge("data/" + tag.getNamespace() + "/tags/" + kind + "/" + tag.getPath() + ".json", () -> bytes, (a, b) -> a);
    }

    private static void collectIds(JsonElement ing, Set<String> into) {
        collectAll(ing, into);
        into.remove("minecraft:air"); // a tag containing air is an empty stack on the client
    }

    private static void collectAll(JsonElement ing, Set<String> into) {
        if (ing == null) return;
        if (ing.isJsonArray()) for (JsonElement e : ing.getAsJsonArray()) collectAll(e, into);
        else if (ing.isJsonObject() && ing.getAsJsonObject().has("children")) collectAll(ing.getAsJsonObject().get("children"), into);
        else if (ing.isJsonObject() && ing.getAsJsonObject().has("item")) into.add(ing.getAsJsonObject().get("item").getAsString());
        else if (ing.isJsonObject() && ing.getAsJsonObject().has("items")) into.add(ing.getAsJsonObject().get("items").getAsString());
    }

    public static synchronized int count() {
        return RECIPES.size();
    }
}
