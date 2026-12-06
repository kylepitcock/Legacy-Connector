package org.kylepitcock.legacyconnector.compat.tinkers;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.function.Predicate;

/**
 * Compat label: Tinkers' Construct 1.7.10 to the native 1.21.1 mod. Pure data helpers: the names of the native fluids and the recipe
 * documents (melting, casting table, casting basin) that the legacy smeltery registrations become. Kept free of game classes so the
 * mapping is unit tested; the formats follow the native mod's recipe serializers and are not yet verified against a running native mod.
 */
public final class TinkersJson1710 {
    private TinkersJson1710() {}

    public static final String NATIVE_NAMESPACE = "tconstruct";

    /**
     * The native fluid for a 1.7.10 Tinkers fluid name ({@code iron.molten}, {@code emerald.liquid}, {@code glue}), or null. The first
     * candidate that {@code exists} wins, so a name the native mod lacks is skipped instead of guessed.
     */
    public static String nativeFluid(String legacyName, Predicate<String> exists) {
        if (legacyName == null || legacyName.isEmpty()) return null;
        String base = legacyName.toLowerCase(java.util.Locale.ROOT);
        for (String suffix : List.of(".molten", ".liquid")) {
            if (base.endsWith(suffix)) {
                base = base.substring(0, base.length() - suffix.length());
                break;
            }
        }
        base = base.replace('.', '_').replace(' ', '_');
        if (base.equals("aluminium")) base = "aluminum";
        if (base.equals("alubrass")) base = "aluminum_brass";
        for (String path : List.of("molten_" + base, base)) {
            String id = NATIVE_NAMESPACE + ":" + path;
            if (exists.test(id)) return id;
        }
        return null;
    }

    /** Ticks a native smeltery needs to melt an entry whose 1.7.10 melting temperature was {@code temperature}. */
    public static int meltTime(int temperature) {
        return Math.max(10, temperature / 10);
    }

    private static JsonObject item(String id) {
        JsonObject o = new JsonObject();
        o.addProperty("item", id);
        return o;
    }

    public static JsonObject melting(String itemId, String fluidId, int amount, int temperature) {
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", NATIVE_NAMESPACE + ":melting");
        recipe.add("ingredient", item(itemId));
        JsonObject result = new JsonObject();
        result.addProperty("fluid", fluidId);
        result.addProperty("amount", amount);
        recipe.add("result", result);
        recipe.addProperty("temperature", temperature);
        recipe.addProperty("time", meltTime(temperature));
        return recipe;
    }

    /** A casting recipe; {@code castId} may be null (no cast item: the output forms from the fluid alone). */
    public static JsonObject casting(boolean basin, String castId, boolean consumeCast, String fluidId, int amount, String outputId, int coolTime) {
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", NATIVE_NAMESPACE + (basin ? ":casting_basin" : ":casting_table"));
        if (castId != null) {
            recipe.add("cast", item(castId));
            recipe.addProperty("cast_consumed", consumeCast);
        }
        JsonObject fluid = new JsonObject();
        fluid.addProperty("name", fluidId);
        fluid.addProperty("amount", amount);
        recipe.add("fluid", fluid);
        recipe.add("result", item(outputId));
        recipe.addProperty("cooling_time", Math.max(1, coolTime));
        return recipe;
    }
}
