package org.kylepitcock.legacyconnector.compat.thaumaturge;

import legacyconnector.v1_12_2.net.minecraft.block.Block;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Vanilla1122;
import thaumcraft.api.blocks.BlocksTC;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.function.Predicate;

/** Populates TC6's public block handles when Thaumaturge is the provider for the old Thaumcraft API. */
final class LegacyBlocks1122 {
    private LegacyBlocks1122() {}

    static int populate() {
        int populated = 0;
        for (Field field : BlocksTC.class.getFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != Block.class) continue;
            String path = nativePath(field.getName(), candidate -> {
                ResourceLocation candidateId = ResourceLocation.tryBuild("thaumaturge", candidate);
                return candidateId != null && BuiltInRegistries.BLOCK.containsKey(candidateId);
            });
            if (path == null) continue;
            ResourceLocation id = ResourceLocation.tryBuild("thaumaturge", path);
            if (id == null) continue;
            var nativeBlock = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
            if (nativeBlock == null) continue;
            Block legacyBlock = Vanilla1122.standInBlock(nativeBlock);
            if (!field.getType().isInstance(legacyBlock)) continue;
            try {
                if (field.get(null) == null) {
                    field.set(null, legacyBlock);
                    populated++;
                }
            } catch (IllegalAccessException | RuntimeException ignored) {
                // API fields that cannot be assigned keep their original value; unrelated mods must still load.
            }
        }
        return populated;
    }

    static String nativePath(String legacyField, Predicate<String> nativeBlockExists) {
        String path = switch (legacyField == null ? "" : legacyField) {
            case "stoneAncient" -> "stone_ancient";
            case "stoneAncientTile" -> "stone_ancient_tile";
            case "stairsAncient" -> "stairs_ancient_tile";
            case "stoneEldritchTile" -> "stone_eldritch_tile";
            case "amberBlock" -> "amber_block";
            case "amberBrick" -> "amber_brick";
            default -> null;
        };
        if (path == null) return null;
        return nativeBlockExists.test(path) ? path : null;
    }

    static boolean isBlockRegistryEvent(String namespace, String registryPath) {
        return "minecraft".equals(namespace) && "block".equals(registryPath);
    }
}
