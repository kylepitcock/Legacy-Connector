package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import org.kylepitcock.legacyconnector.v1_12_2.adapter.LegacyRecipes1122;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.item.crafting.IRecipe;
import legacyconnector.v1_12_2.net.minecraft.item.crafting.Ingredient;
import legacyconnector.v1_12_2.net.minecraft.item.crafting.ShapedRecipes;
import legacyconnector.v1_12_2.net.minecraft.item.crafting.ShapelessRecipes;
import legacyconnector.v1_12_2.net.minecraftforge.oredict.OreDictionary;
import legacyconnector.v1_12_2.net.minecraftforge.oredict.OreIngredient;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import org.kylepitcock.legacyconnector.core.Ids;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.OreDictBridge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Recipes registered by 1.12.2 code (shaped, shapeless, ore dictionary and furnace) become data pack recipes, named after their
 * registry name ({@code <mod>:<name>_code}) or, for smelting, {@code legacyconnector:smelting_1122/<output item>}, so data packs and
 * KubeJS can replace or remove them. A recipe removed from the legacy registries (CraftTweaker's {@code recipes.remove},
 * {@code furnace.remove}) is left out.
 */
public final class RecipeBridge1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Recipes");
    private static final Gson GSON = new Gson();
    private static final List<IRecipe> RECIPES = new ArrayList<>();
    private static final List<Object[]> SMELTING = new ArrayList<>();
    private static final Set<String> TAG_NAMES = new LinkedHashSet<>();
    /** The id each smelting input key got in the last generated pack. */
    private static volatile Map<Object, net.minecraft.resources.ResourceLocation> smeltingIds = Map.of();
    private static long generatedState;

    private RecipeBridge1122() {}

    public static synchronized void add(IRecipe recipe) {
        RECIPES.add(recipe);
    }

    /** The result a mod registered for a smelting input (empty when none; vanilla's own smelting recipes are not listed here). */
    public static synchronized Object[] smeltingFor(ItemStack stack) {
        var listed = legacyconnector.v1_12_2.net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingList();
        for (Object[] s : SMELTING) {
            ItemStack in = (ItemStack) s[0];
            if (in.getItem() == stack.getItem() && (in.getMetadata() == 32767 || in.getMetadata() == stack.getMetadata())
                    && listed.containsKey(in) && !removedByDataPack(in)) return s;
        }
        return null;
    }

    public static synchronized void addSmelting(ItemStack input, ItemStack output, float xp) {
        SMELTING.add(new Object[] {input, output, xp});
    }

    public static synchronized void generate(Map<String, Supplier<byte[]>> out) {
        TAG_NAMES.clear();
        generatedState = state();
        var listed = legacyconnector.v1_12_2.net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingList();
        Map<Object, net.minecraft.resources.ResourceLocation> ids = new java.util.IdentityHashMap<>();
        Set<String> used = new java.util.HashSet<>();
        int emptyResults = 0;
        for (IRecipe r : RECIPES) {
            if (!Registries1122.RECIPES.containsValue(r)) continue; // removed (CraftTweaker, mods)
            try {
                JsonObject json = r instanceof ShapedRecipes s ? shaped(s) : r instanceof ShapelessRecipes s ? shapeless(s) : null;
                var name = r.getRegistryName();
                if (json == null) {
                    if (r instanceof ShapedRecipes || r instanceof ShapelessRecipes) {
                        dropped(r, "an ingredient cannot be expressed (missing item or empty ore name)");
                        continue;
                    }
                    if (name == null || !LegacyRecipes1122.overridesLogic(r)) continue;
                    // a recipe class of the mod's own (IC2's electric-item recipes): the legacy object decides everything
                    json = new JsonObject();
                    json.addProperty("type", LegacyRecipes1122.customType());
                    json.addProperty("legacy", name.toString());
                } else if (LegacyRecipes1122.overridesLogic(r)) {
                    // the mod's own matching or result (upgrades keeping NBT, kits that fit one tier): the pattern is the data pack's, the logic the legacy object's
                    json.addProperty("type", r instanceof ShapedRecipes ? LegacyRecipes1122.shapedType() : LegacyRecipes1122.shapelessType());
                    json.addProperty("legacy", name.toString());
                }
                String ns = Ids.modernModId(name.getNamespace());
                String path = Ids.normalizePath(name.getPath()).replace('/', '_') + "_code";
                byte[] bytes = GSON.toJson(json).getBytes(StandardCharsets.UTF_8);
                out.put("data/" + ns + "/recipe/" + path + ".json", () -> bytes);
            } catch (RuntimeException e) {
                // A recipe whose result item does not exist: the mod's blocks and items did not register (a required library is missing, the load
                // report says which): one summary line instead of one per recipe.
                if (String.valueOf(e.getMessage()).contains("empty result")) {
                    emptyResults++;
                    LOG.debug("Could not translate legacy recipe {}: {}", r.getRegistryName(), e.toString());
                } else {
                    LOG.warn("Could not translate legacy recipe {}: {}", r.getRegistryName(), e.toString());
                }
                dropped(r, e.toString());
            }
        }
        if (emptyResults > 0) {
            LOG.warn("{} legacy recipes were dropped because their result is empty (items or blocks that are not registered; usually a mod whose required library is missing: see MISSING DEPENDENCY in the load report)", emptyResults);
        }
        for (Object[] s : SMELTING) {
            if (!listed.containsKey(s[0])) continue;
            try {
                JsonObject o = new JsonObject();
                o.addProperty("type", "minecraft:smelting");
                o.addProperty("category", "misc");
                JsonElement ing = ingredient(Ingredient.fromStacks((ItemStack) s[0]));
                if (ing == null) {
                    org.kylepitcock.legacyconnector.core.problems.LegacyProblems.record(org.kylepitcock.legacyconnector.core.problems.LegacyProblems.Kind.DROPPED_RECIPE, "(smelting)", "smelting " + s[0], "the input cannot be expressed");
                    continue;
                }
                o.add("ingredient", ing);
                o.add("result", result((ItemStack) s[1]));
                o.addProperty("experience", (Float) s[2]);
                o.addProperty("cookingtime", 200);
                byte[] bytes = GSON.toJson(o).getBytes(StandardCharsets.UTF_8);
                var outId = BuiltInRegistries.ITEM.getKey(Stacks1122.toModern((ItemStack) s[1]).getItem());
                String base = "smelting_1122/" + outId.getNamespace() + "/" + outId.getPath();
                String path = base;
                for (int k = 2; !used.add(path); k++) path = base + "_" + k;
                out.put("data/legacyconnector/recipe/" + path + ".json", () -> bytes);
                ids.put(s[0], net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("legacyconnector", path));
            } catch (RuntimeException e) {
                LOG.warn("Could not translate a legacy furnace recipe: {}", e.toString());
            }
        }
        smeltingIds = ids;
        generateTags(out);
    }

    /** A digest of the legacy recipe registry and smelting list, to notice recipes added or removed after the last generation. */
    private static long state() {
        long h = RECIPES.size() * 31L + SMELTING.size();
        for (IRecipe r : Registries1122.RECIPES.getValues()) h = h * 31 + System.identityHashCode(r);
        var listed = legacyconnector.v1_12_2.net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingList();
        synchronized (listed) {
            for (var e : listed.entrySet()) h += System.identityHashCode(e.getKey()) * 31L + System.identityHashCode(e.getValue());
        }
        return h;
    }

    public static boolean changedSinceGenerate() {
        return (!RECIPES.isEmpty() || !SMELTING.isEmpty()) && state() != generatedState;
    }

    /** Whether a data pack or KubeJS removed the modern smelting recipe made from this legacy input key. */
    private static boolean removedByDataPack(Object input) {
        var id = smeltingIds.get(input);
        if (id == null) return false;
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        return server != null && server.getRecipeManager().byKey(id).isEmpty();
    }

    private static void dropped(IRecipe r, String why) {
        try {
            var name = r.getRegistryName();
            org.kylepitcock.legacyconnector.core.problems.LegacyProblems.record(org.kylepitcock.legacyconnector.core.problems.LegacyProblems.Kind.DROPPED_RECIPE,
                    name == null ? "(unnamed)" : Ids.modernModId(name.getNamespace()), String.valueOf(name), why);
        } catch (RuntimeException e) {
            // a recipe that cannot name itself is not worth more than the warning already logged
        }
    }

    private static JsonObject shaped(ShapedRecipes s) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "minecraft:crafting_shaped");
        o.addProperty("category", "misc");
        Map<String, Character> letters = new LinkedHashMap<>();
        JsonObject key = new JsonObject();
        JsonArray pattern = new JsonArray();
        char next = 'A';
        for (int y = 0; y < s.recipeHeight; y++) {
            StringBuilder row = new StringBuilder();
            for (int x = 0; x < s.recipeWidth; x++) {
                Ingredient ing = s.recipeItems.get(x + y * s.recipeWidth);
                JsonElement j = ingredient(ing);
                if (j == null) {
                    if (ing != Ingredient.EMPTY && ing.getMatchingStacks().length > 0) return null; // an ingredient that cannot be expressed
                    row.append(' ');
                    continue;
                }
                String text = j.toString();
                Character c = letters.get(text);
                if (c == null) {
                    c = next++;
                    letters.put(text, c);
                    key.add(String.valueOf(c), j);
                }
                row.append(c);
            }
            pattern.add(row.toString());
        }
        if (key.size() == 0) return null;
        o.add("pattern", pattern);
        o.add("key", key);
        o.add("result", result(s.getRecipeOutput()));
        return o;
    }

    private static JsonObject shapeless(ShapelessRecipes s) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "minecraft:crafting_shapeless");
        o.addProperty("category", "misc");
        JsonArray ings = new JsonArray();
        for (Ingredient in : s.recipeItems) {
            JsonElement j = ingredient(in);
            if (j == null) return null;
            ings.add(j);
        }
        o.add("ingredients", ings);
        o.add("result", result(s.getRecipeOutput()));
        return o;
    }

    private static JsonElement result(ItemStack output) {
        net.minecraft.world.item.ItemStack modern = Stacks1122.toModern(output).copy();
        if (modern.isEmpty()) throw new IllegalArgumentException("empty result");
        if (modern.getCount() > modern.getMaxStackSize()) modern.setCount(modern.getMaxStackSize());
        var ops = RegistryOps.create(JsonOps.INSTANCE, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        return net.minecraft.world.item.ItemStack.CODEC.encodeStart(ops, modern).getOrThrow();
    }

    /** Ingredient JSON, or null for an empty or inexpressible ingredient. */
    private static JsonElement ingredient(Ingredient ing) {
        if (ing == null || ing == Ingredient.EMPTY) return null;
        if (ing instanceof OreIngredient ore) return tag(ore.mcc$ore());
        if (ing.mcc$source instanceof String name) return tag(name);
        JsonElement shown = shownWithNbt(ing);
        if (shown != null) return shown;
        if (ing instanceof legacyconnector.v1_12_2.net.minecraftforge.common.crafting.IngredientNBT nbt && nbt.mcc$stack() != null) {
            // an exact stack with NBT (potions, enchanted books...): a data component ingredient, so only that variant matches
            var modern = Stacks1122.toModern(nbt.mcc$stack());
            if (!modern.isEmpty() && !modern.getComponentsPatch().isEmpty()) {
                try {
                    var ops = RegistryOps.create(JsonOps.INSTANCE, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
                    return net.minecraft.world.item.crafting.Ingredient.CODEC.encodeStart(ops,
                            net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(false, modern)).getOrThrow();
                } catch (RuntimeException e) {
                    // fall through to the plain item
                }
            }
        }
        Set<String> ids = new LinkedHashSet<>();
        for (ItemStack stack : ing.getMatchingStacks()) {
            if (stack.isEmpty()) continue;
            if (stack.getMetadata() == OreDictionary.WILDCARD_VALUE) {
                var base = ItemBridge1122.modern(stack.getItem(), 0);
                if (base != null) ids.add(BuiltInRegistries.ITEM.getKey(base).toString());
                for (var v : variants(stack)) ids.add(v);
            } else {
                var modern = Stacks1122.toModern(stack);
                if (!modern.isEmpty()) ids.add(BuiltInRegistries.ITEM.getKey(modern.getItem()).toString());
            }
        }
        ids.remove("minecraft:air");
        // a mod ore's deepslate variant is that ore: recipes take it and it is in the ore's tags
        for (String id : new java.util.ArrayList<>(ids)) {
            var twin = TwinOres1122.deepslateForm(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id)));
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

    /** An ingredient registered as stacks with NBT: matched by item as 1.12 did, shown with the NBT (the tier of a machine). Null for others. */
    private static JsonElement shownWithNbt(Ingredient ing) {
        if (ing.getClass() != Ingredient.class) return null;
        List<net.minecraft.world.item.ItemStack> stacks = new ArrayList<>();
        boolean tagged = false;
        for (ItemStack stack : ing.getMatchingStacks()) {
            if (stack.isEmpty()) continue;
            if (stack.getMetadata() == OreDictionary.WILDCARD_VALUE) return null;
            var modern = Stacks1122.toModern(stack);
            if (modern.isEmpty()) continue;
            tagged |= stack.hasTagCompound();
            stacks.add(modern.copyWithCount(1));
        }
        if (!tagged) return null;
        try {
            var ops = RegistryOps.create(JsonOps.INSTANCE, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
            return net.minecraft.world.item.crafting.Ingredient.CODEC.encodeStart(ops, LegacyRecipes1122.ShownStacks.of(stacks)).getOrThrow();
        } catch (RuntimeException e) {
            return null; // the plain item
        }
    }

    private static List<String> variants(ItemStack stack) {
        List<String> out = new ArrayList<>();
        var base = ItemBridge1122.modern(stack.getItem(), 0);
        for (int meta : ItemBridge1122.subtypeMetas(stack.getItem())) {
            if (meta == 0) continue;
            var m = ItemBridge1122.modern(stack.getItem(), meta);
            if (m != null && m != base) out.add(BuiltInRegistries.ITEM.getKey(m).toString());
        }
        return out;
    }

    private static JsonElement tag(String oreName) {
        TAG_NAMES.add(oreName);
        JsonObject j = new JsonObject();
        j.addProperty("tag", OreDictBridge.tagFor(oreName).toString());
        return j;
    }

    private static void generateTags(Map<String, Supplier<byte[]>> out) {
        Map<String, Set<String>> tags = new LinkedHashMap<>();
        for (var e : OreDictionary.mcc$registrations().entrySet()) {
            Set<String> ids = tags.computeIfAbsent(e.getKey(), k -> new LinkedHashSet<>());
            for (ItemStack s : e.getValue()) {
                JsonElement ing = ingredient(Ingredient.fromStacks(s));
                if (ing == null) continue;
                if (ing.isJsonArray()) for (JsonElement x : ing.getAsJsonArray()) ids.add(x.getAsJsonObject().get("item").getAsString());
                else if (ing.getAsJsonObject().has("item")) ids.add(ing.getAsJsonObject().get("item").getAsString());
            }
        }
        for (String name : TAG_NAMES) tags.computeIfAbsent(name, k -> new LinkedHashSet<>());
        for (var e : tags.entrySet()) {
            var tag = OreDictBridge.tagFor(e.getKey());
            JsonObject json = new JsonObject();
            json.addProperty("replace", false);
            JsonArray values = new JsonArray();
            for (String id : e.getValue()) {
                JsonObject v = new JsonObject();
                v.addProperty("id", id);
                v.addProperty("required", false);
                values.add(v);
            }
            json.add("values", values);
            byte[] bytes = GSON.toJson(json).getBytes(StandardCharsets.UTF_8);
            out.merge("data/" + tag.getNamespace() + "/tags/item/" + tag.getPath() + ".json", () -> bytes, (a, b) -> a);
        }
    }
}
