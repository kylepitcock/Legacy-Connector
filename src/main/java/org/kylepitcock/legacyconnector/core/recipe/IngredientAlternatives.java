package org.kylepitcock.legacyconnector.core.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The data pack form of an ingredient that accepts any of several legacy ingredients (an ore dictionary list, a list a mod's recipe holds). */
public final class IngredientAlternatives {
    private IngredientAlternatives() {}

    /**
     * 1.21.1 reads a plain array of item and tag objects only: an alternative that is itself an array (a wildcard stack of an item with several subtypes,
     * Forge's wooden slabs under "slabWood") is merged into it, and a custom ingredient (an object with a type) needs NeoForge's compound ingredient.
     * Null when there is no alternative.
     */
    public static JsonElement of(List<JsonElement> alternatives) {
        Set<JsonElement> flat = new LinkedHashSet<>();
        for (JsonElement alternative : alternatives) add(alternative, flat);
        if (flat.isEmpty()) return null;
        if (flat.size() == 1) return flat.iterator().next();
        boolean custom = flat.stream().anyMatch(e -> e.isJsonObject() && e.getAsJsonObject().has("type"));
        JsonArray values = new JsonArray();
        flat.forEach(values::add);
        if (!custom) return values;
        JsonObject compound = new JsonObject();
        compound.addProperty("type", "neoforge:compound");
        compound.add("children", values);
        return compound;
    }

    private static void add(JsonElement element, Set<JsonElement> into) {
        if (element == null) return;
        if (element.isJsonArray()) {
            for (JsonElement e : element.getAsJsonArray()) add(e, into);
        } else if (element.isJsonObject() && element.getAsJsonObject().has("type")
                && element.getAsJsonObject().get("type").getAsString().equals("neoforge:compound")) {
            add(element.getAsJsonObject().get("children"), into);
        } else {
            into.add(element);
        }
    }
}
