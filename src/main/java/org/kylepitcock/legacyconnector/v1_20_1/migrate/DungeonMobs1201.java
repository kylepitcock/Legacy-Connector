package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.EntityType;

/**
 * Forge's {@code DungeonHooks.addDungeonMob}: 1.21.1 reads a monster room's spawner mobs from the {@code neoforge:monster_room_mobs} data map, so what the
 * mods register in code becomes a data map file of the generated data pack, merged with the entries of vanilla and other mods.
 */
public final class DungeonMobs1201 {
    private static final Map<ResourceLocation, Integer> WEIGHTS = new ConcurrentHashMap<>();

    private DungeonMobs1201() {}

    /** Forge added the rate to what the type already had; returns the new weight. */
    public static float add(EntityType<?> type, int rate) {
        ResourceLocation id = type == null ? null : BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (id == null || rate <= 0) return 0;
        return WEIGHTS.merge(id, rate, Integer::sum);
    }

    /** {@code GeneratedPack.Contributor}. */
    public static void contribute(PackType type, Map<String, Supplier<byte[]>> out) {
        if (type != PackType.SERVER_DATA || WEIGHTS.isEmpty()) return;
        byte[] json = dataMap(WEIGHTS).toString().getBytes(StandardCharsets.UTF_8);
        out.put("data/neoforge/data_maps/entity_type/monster_room_mobs.json", () -> json);
    }

    static JsonObject dataMap(Map<ResourceLocation, Integer> weights) {
        JsonObject values = new JsonObject();
        weights.forEach((id, weight) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("weight", weight);
            values.add(id.toString(), entry);
        });
        JsonObject json = new JsonObject();
        json.add("values", values);
        return json;
    }
}
