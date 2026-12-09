package org.kylepitcock.legacyconnector.v1_6_4.bridge;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Vanilla items a mod of a numeric-id version (1.4.7 to 1.6.4) replaced: it cleared {@code Item.itemsList[id]} of a vanilla item and
 * constructed its own item there. Recipes named items by id, so the vanilla recipes made the mod's item from then on, and the mod's
 * item was accepted wherever the id was asked for (Railcraft's minecart, chest cart and furnace cart have no recipes of their own, #323).
 * The data pack does the same: vanilla crafting recipes that make a replaced item make the replacement, and ingredients naming the
 * vanilla item accept both.
 */
public final class VanillaReplacements {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Recipes");
    private static final Map<Item, Item> REPLACED = new IdentityHashMap<>();

    /** Modern item id of a mod's item to the vanilla item that also serves wherever ingredients name it. */
    private static final Map<String, String> STAND_INS = new java.util.concurrent.ConcurrentHashMap<>();

    private VanillaReplacements() {}

    public static void standIn(String modItem, String vanillaItem) {
        STAND_INS.put(modItem, vanillaItem);
    }

    /** {@code replacement} took the id of the vanilla item {@code vanilla}, which the mod had cleared. */
    public static synchronized void note(Item vanilla, Item replacement) {
        if (vanilla != null && replacement != null && vanilla != replacement) REPLACED.put(vanilla, replacement);
    }

    /** Modern item ids: vanilla item to the item that replaced it. Replacements without a modern item of their own are left out. */
    private static synchronized Map<String, String> ids() {
        Map<String, String> out = new LinkedHashMap<>();
        for (var e : REPLACED.entrySet()) {
            try {
                if (e.getKey().getHasSubtypes()) continue; // one id, many modern items: no single recipe stands for it
                String from = id(e.getKey());
                String to = id(e.getValue());
                if (from.startsWith("minecraft:") && !from.equals("minecraft:air") && !to.startsWith("minecraft:")) out.put(from, to);
            } catch (RuntimeException | LinkageError ex) {
                LOG.warn("Replaced vanilla item {} has no modern form: {}", e.getValue().getClass().getName(), ex.toString());
            }
        }
        return out;
    }

    private static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(new ItemStack(item, 1, 0).mcc$modern().getItem()).toString();
    }

    /** The same for a legacy stack a mod hands out (a broken cart's drop): the stack itself when its item was not replaced. */
    public static ItemStack held(ItemStack stack) {
        var modern = stack.mcc$modern();
        var replaced = result(modern);
        return replaced == modern ? stack : ItemStack.mcc$wrap(replaced);
    }

    /** A recipe result naming a replaced vanilla item ({@code new ItemStack(Item.minecartEmpty)} carried the id) is the replacement. */
    public static net.minecraft.world.item.ItemStack result(net.minecraft.world.item.ItemStack stack) {
        synchronized (VanillaReplacements.class) {
            if (REPLACED.isEmpty()) return stack;
        }
        String to = ids().get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        return to == null ? stack : stack.transmuteCopy(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(to)));
    }

    /** Adds the replacement of every replaced vanilla item among the item ids an ingredient accepts. */
    public static void widen(Set<String> ingredientIds) {
        for (String id : new ArrayList<>(ingredientIds)) {
            String vanilla = STAND_INS.get(id);
            if (vanilla != null) ingredientIds.add(vanilla);
        }
        synchronized (VanillaReplacements.class) {
            if (REPLACED.isEmpty()) return;
        }
        Map<String, String> replaced = ids();
        for (String id : new ArrayList<>(ingredientIds)) {
            String to = replaced.get(id);
            if (to != null) ingredientIds.add(to);
        }
    }

    /** Writes the vanilla crafting recipes that change into {@code out}, under their vanilla names. */
    public static void generate(Map<String, Supplier<byte[]>> out) {
        Map<String, String> replaced = ids();
        if (replaced.isEmpty()) return;
        Gson gson = new Gson();
        List<String> changed = new ArrayList<>();
        try (var vanilla = ServerPacksSource.createVanillaPackSource()) {
            vanilla.listResources(PackType.SERVER_DATA, "minecraft", "recipe", (location, supplier) -> {
                try (var in = new InputStreamReader(supplier.get(), StandardCharsets.UTF_8)) {
                    JsonObject recipe = JsonParser.parseReader(in).getAsJsonObject();
                    if (!rewrite(recipe, replaced)) return;
                    byte[] bytes = gson.toJson(recipe).getBytes(StandardCharsets.UTF_8);
                    out.put("data/minecraft/" + location.getPath(), () -> bytes);
                    changed.add(location.getPath().substring("recipe/".length()).replace(".json", ""));
                } catch (java.io.IOException | RuntimeException e) {
                    LOG.warn("Could not read the vanilla recipe {}: {}", location, e.toString());
                }
            });
        }
        LOG.info("Mods replaced the vanilla item(s) {}: {} vanilla recipe(s) follow {}", replaced, changed.size(), changed);
    }

    /** Whether the crafting recipe makes or takes a replaced item; it is changed in place. */
    private static boolean rewrite(JsonObject recipe, Map<String, String> replaced) {
        if (!recipe.has("type") || !recipe.get("type").getAsString().startsWith("minecraft:crafting_sha")) return false;
        boolean changed = false;
        if (recipe.has("result") && recipe.get("result").isJsonObject()) {
            JsonObject result = recipe.getAsJsonObject("result");
            String to = result.has("id") ? replaced.get(result.get("id").getAsString()) : null;
            if (to != null) {
                result.addProperty("id", to);
                changed = true;
            }
        }
        if (recipe.has("key")) {
            JsonObject key = recipe.getAsJsonObject("key");
            for (String symbol : new ArrayList<>(key.keySet())) {
                JsonElement wider = widened(key.get(symbol), replaced);
                if (wider != null) {
                    key.add(symbol, wider);
                    changed = true;
                }
            }
        }
        if (recipe.has("ingredients")) {
            JsonArray ingredients = recipe.getAsJsonArray("ingredients");
            for (int i = 0; i < ingredients.size(); i++) {
                JsonElement wider = widened(ingredients.get(i), replaced);
                if (wider != null) {
                    ingredients.set(i, wider);
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** The ingredient with the replacements of the items it names added; null when it names none. */
    private static JsonElement widened(JsonElement ingredient, Map<String, String> replaced) {
        JsonArray all = new JsonArray();
        if (ingredient.isJsonArray()) all.addAll(ingredient.getAsJsonArray());
        else all.add(ingredient);
        List<String> add = new ArrayList<>();
        for (JsonElement e : all) {
            if (!e.isJsonObject() || !e.getAsJsonObject().has("item")) continue;
            String to = replaced.get(e.getAsJsonObject().get("item").getAsString());
            if (to != null) add.add(to);
        }
        if (add.isEmpty()) return null;
        for (String id : add) {
            JsonObject j = new JsonObject();
            j.addProperty("item", id);
            all.add(j);
        }
        return all;
    }
}
