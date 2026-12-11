package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.entity.EnumCreatureType;
import legacyconnector.v1_7_10.net.minecraft.world.biome.BiomeGenBase;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.kylepitcock.legacyconnector.core.degraded.LegacyCall;
import org.kylepitcock.legacyconnector.v1_7_10.dimension.LegacyChunkGenerator;

/**
 * The spawn lists of a mod dimension's own chunk provider. 1.7.10's natural spawner asked {@code getPossibleCreatures} of the
 * dimension's generator for every creature type, the mod's own {@code EnumHelper.addCreatureType} ones included; the modern spawner only
 * reads the biome. Entries the biome does not already have are added to the position's potential spawns.
 */
public final class ProviderSpawns1710 {
    private ProviderSpawns1710() {}

    private record Key(EntityType<?> type, int weight, int min, int max) {}

    private static final Map<Key, MobSpawnSettings.SpawnerData> DATA = new ConcurrentHashMap<>();

    /**
     * The one {@code SpawnerData} of these values. The spawner picks an entry, then asks for the list again and checks that the chosen
     * one is in it: a new instance each time never is, and nothing spawns.
     */
    static MobSpawnSettings.SpawnerData data(EntityType<?> type, int weight, int min, int max) {
        int low = Math.max(1, min);
        return DATA.computeIfAbsent(new Key(type, weight, low, Math.max(low, max)),
                k -> new MobSpawnSettings.SpawnerData(k.type(), k.weight(), k.min(), k.max()));
    }

    public static void onPotentialSpawns(LevelEvent.PotentialSpawns e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        if (!(level.getChunkSource().getGenerator() instanceof LegacyChunkGenerator generator) || !generator.mcc$worldType().isEmpty()) return;
        IChunkProvider provider = generator.mcc$provider();
        if (provider == null) return;
        MobCategory category = e.getMobCategory();
        var pos = e.getPos();
        for (EnumCreatureType type : EnumCreatureType.values()) {
            if (type.mcc$modern() != category) continue;
            try {
                List<?> list = provider.getPossibleCreatures(type, pos.getX(), pos.getY(), pos.getZ());
                if (list == null) continue;
                for (Object o : list) {
                    if (!(o instanceof BiomeGenBase.SpawnListEntry entry) || entry.itemWeight <= 0) continue;
                    EntityType<?> modern = SpawnClasses.modernType(entry.entityClass);
                    if (modern == null || modern.getCategory() == MobCategory.MISC || listed(e, modern)) continue;
                    e.addSpawnerData(data(modern, entry.itemWeight, entry.minGroupCount, entry.maxGroupCount));
                }
            } catch (RuntimeException | LinkageError failure) {
                LegacyCall.failed("getPossibleCreatures", provider, failure, null);
            }
        }
    }

    private static boolean listed(LevelEvent.PotentialSpawns e, EntityType<?> type) {
        for (var data : e.getSpawnerDataList()) if (data.type == type) return true;
        return false;
    }
}
