package org.kylepitcock.legacyconnector.compat.tinkers;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Compat label: Tinkers' Construct 1.7.10 (mod id {@code tconstruct}) to Modern Foundry (mod id {@code modernfoundry}). Pure data helpers
 * with no game classes, so the mapping is unit tested: the document shapes follow the files inside the Modern Foundry 1.21.1 jar (materials
 * {@code tinkering/materials/{definition,stats,traits}}, recipe types {@code modernfoundry:melting, casting_table, casting_basin, alloy,
 * melting_fuel, material, material_fluid, material_melting, modifier}).
 */
public final class FoundryData1710 {
    private FoundryData1710() {}

    /** Namespace of the installed native mod ({@code NativeTinkers}); set before anything is written. */
    public static String NS = "modernfoundry";
    /** Namespace of the materials this layer adds (the 1.7.10 add-on materials have no owner mod id). */
    public static final String MATERIAL_NS = "legacyconnector";
    private static final String[] TIERS = {"wood", "stone", "iron", "diamond", "netherite"};

    /** One 1.7.10 {@code ToolMaterial} (with the optional bow data registered under the same id). */
    public record Material(String name, int harvest, int durability, int miningSpeed, int attack, float handleModifier, int reinforced,
                           float stonebound, Integer bowDrawSpeed, Float bowFlightSpeed, Integer bowDurability, boolean craftable) {}

    /** One {@code PatternBuilder} item to material registration: {@code value} is in 1.7.10 units (an ingot is 2). */
    public record MaterialItem(String itemId, String materialName, int value) {}

    // ---- names -------------------------------------------------------------------------------------------------------------------

    /** snake_case of a 1.7.10 material or fluid name ({@code BlueSlime}, {@code aluminum brass}, {@code pigiron.molten}). */
    public static String snake(String name) {
        if (name == null) return "";
        String s = name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        s = s.replaceAll("^_+|_+$", "");
        return switch (s) {
            case "aluminium" -> "aluminum";
            case "pigiron" -> "pig_iron";
            case "blue_slime", "blueslime" -> "earthslime";
            case "slime" -> "slimeball";
            case "stone" -> "rock";
            case "aluminum_brass", "alubrass" -> "aluminum_brass";
            default -> s;
        };
    }

    /**
     * The native fluid for a 1.7.10 fluid name ({@code iron.molten}, {@code emerald.liquid}, {@code stone.seared}) or null. Only a fluid
     * that {@code exists} counts, so a name Modern Foundry lacks is skipped instead of guessed.
     */
    public static String nativeFluid(String legacyName, Predicate<String> exists) {
        if (legacyName == null || legacyName.isEmpty()) return null;
        String base = legacyName.toLowerCase(Locale.ROOT);
        for (String suffix : List.of(".molten", ".liquid", ".seared", ".fluid")) {
            if (base.endsWith(suffix)) {
                base = base.substring(0, base.length() - suffix.length());
                if (suffix.equals(".seared") && base.equals("stone")) base = "seared_stone";
                break;
            }
        }
        base = base.replace('.', '_').replace(' ', '_');
        base = switch (base) {
            case "aluminium" -> "aluminum";
            case "pigiron" -> "pig_iron";
            case "shiny" -> "platinum";
            case "blueslime", "slime_blue", "slimeblue" -> "earth_slime";
            case "stone" -> "seared_stone";
            case "ender" -> "ender";
            default -> base;
        };
        for (String path : List.of("molten_" + base, base)) {
            String id = NS + ":" + path;
            if (exists.test(id)) return id;
        }
        return null;
    }

    // ---- units -------------------------------------------------------------------------------------------------------------------

    /** 1.7.10 smeltery units (ingot 144) to Modern Foundry millibuckets (ingot 90). */
    public static int amount(int legacy) {
        return Math.max(1, Math.round(legacy * 90f / 144f));
    }

    /** A time that follows the curve of the Modern Foundry melting recipes (temperature and amount): about {@code (2 + 0.153 sqrt(T)) sqrt(amount)}. */
    public static int meltTime(int temperature, int nativeAmount) {
        double k = 1.97 + 0.153 * Math.sqrt(Math.max(0, temperature));
        return Math.max(1, (int) Math.round(k * Math.sqrt(Math.max(1, nativeAmount))));
    }

    public static int tier(int harvest) {
        return Math.max(0, Math.min(TIERS.length - 1, harvest));
    }

    // ---- materials ---------------------------------------------------------------------------------------------------------------

    public static JsonObject definition(Material m) {
        JsonObject o = new JsonObject();
        o.addProperty("tier", tier(m.harvest()));
        o.addProperty("craftable", m.craftable());
        o.addProperty("hidden", false);
        o.addProperty("sortOrder", 0);
        return o;
    }

    public static JsonObject stats(Material m) {
        JsonObject head = new JsonObject();
        head.addProperty("durability", Math.max(1, m.durability()));
        head.addProperty("mining_speed", m.miningSpeed() / 100f);
        head.addProperty("melee_attack", (float) m.attack());
        head.addProperty("mining_tier", "minecraft:" + TIERS[tier(m.harvest())]);
        JsonObject handle = new JsonObject();
        handle.addProperty("durability", m.handleModifier() - 1f);
        JsonObject stats = new JsonObject();
        stats.add(NS + ":head", head);
        stats.add(NS + ":handle", handle);
        stats.add(NS + ":binding", new JsonObject());
        if (m.bowDrawSpeed() != null && m.bowFlightSpeed() != null) {
            JsonObject limb = new JsonObject();
            limb.addProperty("draw_speed", (20 - m.bowDrawSpeed()) / 50f);
            limb.addProperty("velocity", m.bowFlightSpeed() - 1f);
            limb.addProperty("accuracy", 0f);
            limb.addProperty("durability", m.bowDurability() != null && m.bowDurability() > 0 ? m.bowDurability() : Math.max(1, m.durability()));
            stats.add(NS + ":limb", limb);
        }
        JsonObject wrapped = new JsonObject();
        wrapped.add("stats", stats);
        return wrapped;
    }

    /** The traits of a material, or null when it has none: stonebound/jagged from the legacy stonebound value, reinforced from its level. */
    public static JsonObject traits(Material m) {
        JsonArray defaults = new JsonArray();
        if (m.stonebound() > 0) defaults.add(trait("stonebound", 1));
        else if (m.stonebound() < 0) defaults.add(trait("jagged", 1));
        if (m.reinforced() > 0) defaults.add(trait("reinforced", Math.min(5, m.reinforced())));
        if (defaults.isEmpty()) return null;
        JsonObject o = new JsonObject();
        o.add("default", defaults);
        return o;
    }

    private static JsonObject trait(String name, int level) {
        JsonObject o = new JsonObject();
        o.addProperty("level", level);
        o.addProperty("name", NS + ":" + name);
        return o;
    }

    /** A {@code modernfoundry:material} recipe: an item that can be turned into parts of the material. {@code materialId} is namespaced. */
    public static JsonObject materialItem(String recipeId, MaterialItem item, String materialId) {
        JsonObject o = typed("material", recipeId);
        o.add("ingredient", itemIngredient(item.itemId()));
        o.addProperty("material", materialId);
        int units = item.value();
        // 1.7.10 counts half units (an ingot is 2): Modern Foundry counts whole ones, and needs more than one item for a half unit.
        if (units <= 1) {
            o.addProperty("needed", 2);
            o.addProperty("value", 1);
        } else {
            o.addProperty("needed", 1);
            o.addProperty("value", units / 2);
        }
        return o;
    }

    /** Casting a material's part from its fluid ({@code material_fluid}) with the amount of one unit. */
    public static JsonObject materialFluid(String recipeId, String fluidId, int unitAmount, String materialId, int temperature) {
        JsonObject o = typed("material_fluid", recipeId);
        o.add("fluid", fluid(fluidId, unitAmount));
        o.addProperty("output", materialId);
        o.addProperty("temperature", Math.max(1, temperature));
        return o;
    }

    /** Melting a part of a material back to its fluid ({@code material_melting}). */
    public static JsonObject materialMelting(String recipeId, String materialId, String fluidId, int unitAmount, int temperature) {
        JsonObject o = typed("material_melting", recipeId);
        o.addProperty("input", materialId);
        o.add("result", fluid(fluidId, unitAmount));
        o.addProperty("temperature", Math.max(1, temperature));
        return o;
    }

    // ---- smeltery ----------------------------------------------------------------------------------------------------------------

    public static JsonObject melting(String recipeId, String itemId, String fluidId, int legacyAmount, int temperature) {
        int amount = amount(legacyAmount);
        JsonObject o = typed("melting", recipeId);
        o.add("ingredient", itemIngredient(itemId));
        o.add("result", fluid(fluidId, amount));
        o.addProperty("temperature", Math.max(1, temperature));
        o.addProperty("time", meltTime(temperature, amount));
        return o;
    }

    /** A casting table or basin recipe; {@code castId} may be null (the output forms from the fluid alone). */
    public static JsonObject casting(String recipeId, boolean basin, String castId, boolean consumeCast, String fluidId, int legacyAmount,
                                     String outputId, int coolTime) {
        JsonObject o = typed(basin ? "casting_basin" : "casting_table", recipeId);
        if (castId != null) {
            o.add("cast", itemIngredient(castId));
            if (consumeCast) o.addProperty("cast_consumed", true);
        }
        o.addProperty("cooling_time", Math.max(1, coolTime));
        o.add("fluid", fluid(fluidId, amount(legacyAmount)));
        o.addProperty("result", outputId);
        return o;
    }

    /** An alloy; {@code inputs} are fluid ids with legacy amounts. */
    public static JsonObject alloy(String recipeId, List<String> inputIds, List<Integer> inputAmounts, String resultId, int resultAmount,
                                   int temperature) {
        JsonObject o = typed("alloy", recipeId);
        JsonArray inputs = new JsonArray();
        for (int i = 0; i < inputIds.size(); i++) inputs.add(fluid(inputIds.get(i), amount(inputAmounts.get(i))));
        o.add("inputs", inputs);
        o.add("result", fluid(resultId, amount(resultAmount)));
        o.addProperty("temperature", temperature);
        return o;
    }

    /** A smeltery fuel; {@code power} is the 1.7.10 burn rate and {@code duration} its ticks per 1.7.10 unit. */
    public static JsonObject fuel(String recipeId, String fluidId, int power, int duration) {
        JsonObject o = typed("melting_fuel", recipeId);
        o.addProperty("duration", Math.max(1, duration));
        o.add("fluid", fluid(fluidId, 50));
        o.addProperty("rate", Math.max(1, power));
        o.addProperty("temperature", 1000);
        return o;
    }

    /** An alternative input for a native modifier registered by an add-on (1.7.10 modifier key to the native modifier, same item cost). */
    public static JsonObject modifier(String recipeId, String modifierId, List<String> inputItemIds) {
        JsonObject o = typed("modifier", recipeId);
        o.addProperty("allow_crystal", true);
        JsonArray inputs = new JsonArray();
        for (String id : inputItemIds) inputs.add(itemIngredient(id));
        o.add("inputs", inputs);
        o.addProperty("level", 1);
        o.addProperty("result", modifierId);
        JsonObject slots = new JsonObject();
        slots.addProperty("upgrades", 1);
        o.add("slots", slots);
        JsonObject tools = new JsonObject();
        tools.addProperty("tag", NS + ":modifiable");
        o.add("tools", tools);
        return o;
    }

    /** True for a legacy namespace the native mod already covers by tags ({@code minecraft}). */
    public static boolean coveredNatively(String itemId) {
        return itemId != null && itemId.startsWith("minecraft:");
    }

    public static boolean nativeMaterial(String snakeName, Set<String> nativeMaterials) {
        return nativeMaterials.contains(snakeName);
    }

    // ---- shared ------------------------------------------------------------------------------------------------------------------

    private static JsonObject typed(String type, String recipeId) {
        JsonObject o = new JsonObject();
        o.addProperty("type", NS + ":" + type);
        o.addProperty("id", recipeId);
        return o;
    }

    private static JsonObject itemIngredient(String id) {
        JsonObject o = new JsonObject();
        o.addProperty("item", id);
        return o;
    }

    private static JsonObject fluid(String fluidId, int amount) {
        JsonObject o = new JsonObject();
        o.addProperty("amount", amount);
        o.addProperty("fluid", fluidId);
        return o;
    }
}
