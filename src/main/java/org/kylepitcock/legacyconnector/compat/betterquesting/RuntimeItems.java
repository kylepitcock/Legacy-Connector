package org.kylepitcock.legacyconnector.compat.betterquesting;

import com.google.gson.JsonObject;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Compat label: Better Questing. Resolves the item stacks of a quest book through the layer's own registries at runtime, so the
 * numeric 1.7.10 IDs ({@code id:2}) and the registry names of 1.7.10 and 1.12.2 ({@code id:8}) need no table. Stacks with NBT are not
 * resolved (there is no component selector), wildcard damage is not an item.
 */
public final class RuntimeItems implements BookConverter.Items {
    private static final Set<String> KNOWN = Set.of("id:2", "id:8", "Damage:2", "Count:1", "Count:3", "tag:10", "OreDict:8");
    private static final int WILDCARD = Short.MAX_VALUE;

    @Override
    public String resolve(JsonObject stack, boolean ignoreNbt, String[] why) {
        for (String key : stack.keySet()) {
            if (!KNOWN.contains(key)) {
                why[0] = "unrecognized fields " + key;
                return null;
            }
        }
        if (!ignoreNbt && stack.has("tag:10") && stack.get("tag:10").isJsonObject() && stack.getAsJsonObject("tag:10").size() > 0) {
            why[0] = "legacy NBT needs a component selector";
            return null;
        }
        int meta = stack.has("Damage:2") ? stack.get("Damage:2").getAsInt() : 0;
        if (meta == WILDCARD) {
            why[0] = "wildcard damage is not one item";
            return null;
        }
        try {
            net.minecraft.world.item.ItemStack modern = null;
            if (stack.has("id:2")) {
                modern = Lane1710.stack(stack.get("id:2").getAsInt(), null, meta);
            } else if (stack.has("id:8")) {
                String name = stack.get("id:8").getAsString();
                modern = Lane1710.stack(-1, name, meta);
                if (modern == null || modern.isEmpty()) modern = Lane1122.stack(name, meta);
            }
            if (modern == null || modern.isEmpty()) {
                why[0] = "missing registered item or matching metadata";
                return null;
            }
            return BuiltInRegistries.ITEM.getKey(modern.getItem()).toString();
        } catch (RuntimeException | LinkageError e) {
            why[0] = "item lookup failed: " + e;
            return null;
        }
    }

    @Override
    public String oreTag(String ore) {
        try {
            return Lane1710.oreTag(ore);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** 1.7.10 shim lookups (kept in a nested class so a lane's shim is only loaded when asked). */
    private static final class Lane1710 {
        static net.minecraft.world.item.ItemStack stack(int id, String name, int meta) {
            legacyconnector.v1_7_10.net.minecraft.item.Item item = name == null
                    ? legacyconnector.v1_7_10.net.minecraft.item.Item.getItemById(id)
                    : legacyconnector.v1_7_10.net.minecraft.item.Item.itemRegistry.getObject(name) instanceof legacyconnector.v1_7_10.net.minecraft.item.Item i ? i : null;
            if (item == null) return null;
            return legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$toModern(new legacyconnector.v1_7_10.net.minecraft.item.ItemStack(item, 1, meta));
        }

        static String oreTag(String ore) {
            if (legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary.getOres(ore, false).isEmpty()) return null;
            return org.kylepitcock.legacyconnector.v1_7_10.bridge.OreDictBridge.tagFor(ore).toString();
        }
    }

    private static final class Lane1122 {
        static net.minecraft.world.item.ItemStack stack(String name, int meta) {
            legacyconnector.v1_12_2.net.minecraft.item.Item item = legacyconnector.v1_12_2.net.minecraft.item.Item.getByNameOrId(name);
            if (item == null) return null;
            return org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.toModern(new legacyconnector.v1_12_2.net.minecraft.item.ItemStack(item, 1, meta));
        }
    }
}
