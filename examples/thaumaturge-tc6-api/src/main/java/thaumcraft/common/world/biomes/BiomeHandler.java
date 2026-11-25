package thaumcraft.common.world.biomes;

import com.leclowndu93150.thaumaturge.registry.TTDataMaps;
import legacyconnector.v1_12_2.net.minecraft.world.biome.Biome;
import legacyconnector.v1_12_2.net.minecraftforge.common.BiomeDictionary;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.HashMap;
import java.util.List;

public final class BiomeHandler {
    public static final HashMap<Integer,Integer> dimensionBlacklist = new HashMap<>();
    public static final HashMap<Integer,Integer> biomeBlacklist = new HashMap<>();
    public static final HashMap<BiomeDictionary.Type,List<?>> biomeInfo = new HashMap<>();

    private BiomeHandler() {}

    public static void addDimBlacklist(int id, int flags) {
        dimensionBlacklist.put(id, flags);
    }

    public static int getDimBlacklist(int id) {
        return dimensionBlacklist.getOrDefault(id, -1);
    }

    public static void addBiomeBlacklist(int id, int flags) {
        biomeBlacklist.put(id, flags);
    }

    public static int getBiomeBlacklist(int id) {
        return biomeBlacklist.getOrDefault(id, -1);
    }

    public static float getBiomeAuraModifier(Biome biome) {
        float total = 0;
        int matches = 0;
        for (var type : BiomeDictionary.getTypes(biome)) {
            List<?> settings = biomeInfo.get(type);
            if (settings != null && !settings.isEmpty() && settings.get(0) instanceof Number value) {
                total += value.floatValue();
                matches++;
            }
        }
        if (matches != 0) return total / matches;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || biome.getRegistryName() == null) return 0.5F;
        var id = ResourceLocation.tryParse(biome.getRegistryName().toString());
        if (id == null) return 0.5F;
        return server.registryAccess().registryOrThrow(Registries.BIOME).getHolder(id)
                .map(holder -> holder.getData(TTDataMaps.BIOME_AURA_MODIFIER))
                .map(modifier -> modifier.value()).orElse(0.5F);
    }
}
