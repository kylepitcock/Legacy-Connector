package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Monster spawner data in the two formats: 1.12 held the entity itself in {@code SpawnData} and {@code {Entity, Weight}} entries in
 * {@code SpawnPotentials}; the modern spawner wants {@code SpawnData.entity} and {@code {data: {entity}, weight}} entries. Either format is
 * accepted by both conversions.
 */
public final class SpawnerNbt1122 {
    private SpawnerNbt1122() {}

    public static CompoundTag toModern(CompoundTag spawner) {
        CompoundTag out = spawner.copy();
        if (out.contains("SpawnData", Tag.TAG_COMPOUND)) {
            CompoundTag data = out.getCompound("SpawnData");
            if (!data.contains("entity", Tag.TAG_COMPOUND)) out.put("SpawnData", wrap(data));
        }
        if (out.contains("SpawnPotentials", Tag.TAG_LIST)) {
            ListTag list = new ListTag();
            for (Tag t : out.getList("SpawnPotentials", Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag) t;
                if (entry.contains("Entity", Tag.TAG_COMPOUND)) {
                    CompoundTag modern = new CompoundTag();
                    modern.putInt("weight", Math.max(1, entry.getInt("Weight")));
                    modern.put("data", wrap(entry.getCompound("Entity")));
                    list.add(modern);
                } else {
                    list.add(entry);
                }
            }
            out.put("SpawnPotentials", list);
        }
        return out;
    }

    public static CompoundTag toLegacy(CompoundTag spawner) {
        CompoundTag out = spawner.copy();
        if (out.contains("SpawnData", Tag.TAG_COMPOUND)) {
            CompoundTag data = out.getCompound("SpawnData");
            if (data.contains("entity", Tag.TAG_COMPOUND)) out.put("SpawnData", data.getCompound("entity"));
        }
        if (out.contains("SpawnPotentials", Tag.TAG_LIST)) {
            ListTag list = new ListTag();
            for (Tag t : out.getList("SpawnPotentials", Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag) t;
                if (entry.contains("data", Tag.TAG_COMPOUND)) {
                    CompoundTag legacy = new CompoundTag();
                    legacy.putInt("Weight", entry.getInt("weight"));
                    legacy.put("Entity", entry.getCompound("data").getCompound("entity"));
                    list.add(legacy);
                } else {
                    list.add(entry);
                }
            }
            out.put("SpawnPotentials", list);
        }
        return out;
    }

    /** The modern spawn data of a 1.12 spawner entity compound, under the entity's modern id. */
    private static CompoundTag wrap(CompoundTag entity) {
        CompoundTag copy = entity.copy();
        String id = copy.getString("id");
        if (!id.isEmpty()) copy.putString("id", Registries1122.modernEntityId(id));
        CompoundTag data = new CompoundTag();
        data.put("entity", copy);
        return data;
    }
}
