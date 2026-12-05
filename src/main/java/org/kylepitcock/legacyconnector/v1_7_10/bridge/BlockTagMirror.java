package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;

/**
 * The block side of ore dictionary tags. The ore dictionary lists item stacks, so only item tags were written and an ore, storage block, log or
 * sapling had its tag in the inventory but not in the world (veins, tree fellers and modern recipes check block tags). A block gets the tag when
 * every item that places it is in the item tag, so a block that keeps unrelated subtypes in one block is not tagged whole. Blocks that answer
 * Forge's {@code isWood} with true are logs whatever the mod named them in the ore dictionary (RedPower's rubber wood is "woodRubber").
 */
final class BlockTagMirror {
    private BlockTagMirror() {}

    static boolean mirrored(ResourceLocation tag) {
        String s = tag.toString();
        return s.startsWith("c:ores/") || s.startsWith("c:storage_blocks/") || s.equals("minecraft:logs") || s.equals("minecraft:planks")
                || s.equals("minecraft:saplings") || s.equals("minecraft:wooden_slabs") || s.equals("minecraft:wooden_stairs");
    }

    private static Map<Block, List<String>> itemsByBlock() {
        Map<Block, List<String>> out = new HashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof BlockItem b)) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals("minecraft")) continue;
            out.computeIfAbsent(b.getBlock(), k -> new java.util.ArrayList<>(1)).add(id.toString());
        }
        return out;
    }

    /** The ids of the mods' blocks all of whose items are in {@code itemIds}. */
    static Set<String> blocksOf(Set<String> itemIds) {
        Set<String> out = new LinkedHashSet<>();
        if (itemIds.isEmpty()) return out;
        for (var e : itemsByBlock().entrySet()) {
            if (itemIds.containsAll(e.getValue())) out.add(BuiltInRegistries.BLOCK.getKey(e.getKey()).toString());
        }
        return out;
    }

    static Set<String> itemsOf(Set<String> blockIds) {
        Set<String> out = new LinkedHashSet<>();
        for (var e : itemsByBlock().entrySet()) {
            if (blockIds.contains(BuiltInRegistries.BLOCK.getKey(e.getKey()).toString())) out.addAll(e.getValue());
        }
        return out;
    }

    /** The legacy blocks that say they are wood ({@code Block.isWood}, which tree capitators and leaf decay asked). */
    static Set<String> woodBlocks() {
        Set<String> out = new LinkedHashSet<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof LegacyBlockAdapter adapter) || !(adapter.legacy() instanceof legacyconnector.v1_7_10.net.minecraft.block.Block legacy)) continue;
            if (!LegacyBlockAdapter.overrides(legacy, "isWood", IBlockAccess.class, int.class, int.class, int.class)) continue;
            try {
                if (legacy.isWood(null, 0, 0, 0)) out.add(BuiltInRegistries.BLOCK.getKey(block).toString());
            } catch (RuntimeException | LinkageError ignored) {
                // an answer that depends on the block in the world: no tag for the block as a whole
            }
        }
        return out;
    }
}
