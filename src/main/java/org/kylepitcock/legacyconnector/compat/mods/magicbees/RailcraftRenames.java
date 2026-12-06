package org.kylepitcock.legacyconnector.compat.mods.magicbees;

import java.util.Optional;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.kylepitcock.legacyconnector.core.LegacyMods;

/** Resolve a removed Railcraft block ID through Railcraft's own migration callback. */
public final class RailcraftRenames {
    private RailcraftRenames() {}

    public static Object resolve(Object existing, String namespace, String name) {
        if (existing != null || !"railcraft".equals(namespace)) return existing;
        var mod = LegacyMods.byLegacyId(namespace, "1.12.2");
        if (mod == null || mod.mainClass == null) return null;
        try {
            Class<?> remapper = Class.forName("mods.railcraft.common.core.Remapper", true, mod.mainClass.getClassLoader());
            Object result = remapper.getMethod("remap", String.class).invoke(null, name);
            if (result instanceof Optional<?> optional && optional.orElse(null) instanceof Block block) {
                var registryName = block.getRegistryName();
                if (registryName != null && "railcraft".equals(registryName.getNamespace())
                        && ForgeRegistries.BLOCKS.getValue(registryName) == block) return block;
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            // Preserve the original integration's error when the old mod has no usable remapper.
        }
        return null;
    }
}
