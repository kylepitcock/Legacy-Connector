package org.kylepitcock.legacyconnector.compat.crafttweaker;

import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Vanilla1122;

/** Fill CraftTweaker 4's bracket index with host items using the same stable legacy wrapper as inventory conversion.
 * Keep any name that the original compiler already assigned, including legacy metadata-bearing items. */
public final class NativeBrackets1122 {
    public static void addHostItems(Map<String, Item> itemNames) {
        for (var entry : BuiltInRegistries.ITEM.entrySet()) {
            String name = entry.getKey().location().toString();
            if (!itemNames.containsKey(name)) itemNames.put(name, Vanilla1122.itemForModern(entry.getValue()));
        }
    }

    private NativeBrackets1122() {}
}
