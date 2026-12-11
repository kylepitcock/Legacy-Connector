package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * The mining tags of 1.12.2 blocks, from the harvest tool and level the block declares ({@code setHarvestLevel}, or an override of
 * {@code getHarvestTool}/{@code getHarvestLevel}), so modern tools mine them at the right speed and only drop them at the level Forge 1.12 demanded.
 * A block without a declared tool whose material needs one (rock, iron) is a pickaxe block of level 0, as in 1.12.
 */
public final class ToolTags1122 {
    private static final String[] TIERS = {null, "minecraft:needs_stone_tool", "minecraft:needs_iron_tool", "minecraft:needs_diamond_tool"};

    private ToolTags1122() {}

    public static void contribute(Map<String, Supplier<byte[]>> out) {
        Map<String, Set<String>> tags = new LinkedHashMap<>();
        for (Block b : BlockBridge1122.modBlocks()) {
            // a block split by the tags of its subtypes (SubtypeBlocks1122) has tool tags per block, from its own subtypes
            for (var part : SubtypeBlocks1122.parts(b)) {
                try {
                    tagBlock(b, BuiltInRegistries.BLOCK.getKey(part.block()).toString(), tags, part.blockMetas());
                } catch (RuntimeException | LinkageError e) {
                    // a harvest rule that needs a world: the block has no tool tags
                }
            }
        }
        // deepslate ore variants: the base ore's tool tags
        for (var twin : TwinOres1122.all()) {
            if (twin.compat()) continue;
            String base = BuiltInRegistries.BLOCK.getKey(twin.base()).toString();
            String deep = BuiltInRegistries.BLOCK.getKey(twin.block()).toString();
            for (var ids : tags.values()) if (ids.contains(base)) ids.add(deep);
        }
        Map<String, Set<String>> itemTags = new LinkedHashMap<>();
        oreTags(tags, itemTags);
        contributeItems(out, itemTags);
        for (var e : tags.entrySet()) {
            String[] rl = e.getKey().split(":");
            JsonObject json = new JsonObject();
            json.addProperty("replace", false);
            JsonArray values = new JsonArray();
            e.getValue().forEach(values::add);
            json.add("values", values);
            byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
            out.put("data/" + rl[0] + "/tags/block/" + rl[1] + ".json", () -> bytes);
        }
    }

    /**
     * The common ore tags of every ore the ore dictionary lists: {@code c:ores}, {@code c:ores/<metal>} and the ground
     * ({@code c:ores_in_ground/...}). Items are exact (one per subtype). A 1.12 block is one modern block with all its subtypes, and a block
     * tag names the whole block, so it gets a metal or ground tag only when every ore in it has it: a block of nine metals is in
     * {@code c:ores} and in no metal's tag (tagged with all nine, a copper ore also read as tin, silver and lead).
     */
    private static void oreTags(Map<String, Set<String>> blocks, Map<String, Set<String>> items) {
        for (var e : TwinOres1122.oreEntries().entrySet()) {
            Block legacy = e.getKey();
            var modern = BlockBridge1122.modern(legacy);
            var item = ItemBridge1122.itemOf(legacy);
            if (modern == null) continue;
            if (BuiltInRegistries.BLOCK.getKey(modern).toString().startsWith("minecraft:")) continue;
            var ores = e.getValue();
            var baseTwin = TwinOres1122.of(modern);
            if (item != null) {
                // the items are exact: one per subtype, whichever block holds it
                for (var variant : ItemBridge1122.variants(item).entrySet()) {
                    int meta = variant.getKey();
                    Set<String> names = TwinOres1122.namesOf(ores, meta);
                    if (names.isEmpty()) continue;
                    Set<String> own = oreTagsOf(names);
                    String id = BuiltInRegistries.ITEM.getKey(variant.getValue()).toString();
                    tag(items, "c:ores", id);
                    own.forEach(t -> tag(items, t, id));
                    String ground = TwinOres1122.ground(legacy, item, meta, names);
                    // a stone ore is only known to be one when it is the kind that has a deepslate form
                    if (ground == null && baseTwin != null) ground = "stone";
                    if (ground != null && !ground.isEmpty()) tag(items, "c:ores_in_ground/" + ground, id);
                    var deep = baseTwin == null ? null : baseTwin.items().get(meta);
                    if (deep == null) continue;
                    String deepId = BuiltInRegistries.ITEM.getKey(deep).toString();
                    tag(items, "c:ores", deepId);
                    own.forEach(t -> tag(items, t, deepId));
                    tag(items, "c:ores_in_ground/deepslate", deepId);
                }
            }
            // a block tag names the whole block: the tags every ore of the block has. A split block (SubtypeBlocks1122) has one block per
            // group of subtypes with the same tags, so each of its blocks gets its exact tags; any other block holds all its subtypes
            for (var part : SubtypeBlocks1122.parts(legacy)) {
                String block = BuiltInRegistries.BLOCK.getKey(part.block()).toString();
                var twin = TwinOres1122.of(part.block());
                if (item == null) {
                    tag(blocks, "c:ores", block);
                    OreHost.common(ores.values().stream().map(ToolTags1122::oreTagsOf).toList()).forEach(t -> tag(blocks, t, block));
                    continue;
                }
                List<Set<String>> metals = new ArrayList<>();
                List<Set<String>> deepMetals = new ArrayList<>();
                Set<String> grounds = new LinkedHashSet<>();
                for (var variant : ItemBridge1122.variants(item).entrySet()) {
                    int meta = variant.getKey();
                    if (part.itemMetas() != null && !part.itemMetas().contains(meta)) continue;
                    Set<String> names = TwinOres1122.namesOf(ores, meta);
                    if (names.isEmpty()) continue;
                    Set<String> own = oreTagsOf(names);
                    metals.add(own);
                    String ground = TwinOres1122.ground(legacy, item, meta, names);
                    if (ground == null && baseTwin != null) ground = "stone";
                    grounds.add(ground == null ? "" : ground);
                    if (baseTwin != null && baseTwin.items().get(meta) != null && (twin == null || twin.metas().isEmpty() || twin.metas().contains(meta))) {
                        deepMetals.add(own);
                    }
                }
                if (part.itemMetas() == null || !metals.isEmpty()) tag(blocks, "c:ores", block);
                OreHost.common(metals).forEach(t -> tag(blocks, t, block));
                if (twin != null && !twin.compat()) {
                    String deepBlock = BuiltInRegistries.BLOCK.getKey(twin.block()).toString();
                    OreHost.common(deepMetals).forEach(t -> tag(blocks, t, deepBlock));
                }
                if (grounds.size() == 1 && !grounds.contains("")) tag(blocks, "c:ores_in_ground/" + grounds.iterator().next(), block);
            }
        }
        for (var twin : TwinOres1122.all()) {
            if (twin.compat()) continue;
            String deep = BuiltInRegistries.BLOCK.getKey(twin.block()).toString();
            tag(blocks, "c:ores", deep);
            tag(blocks, "c:ores_in_ground/deepslate", deep);
        }
    }

    /** The {@code c:ores/<metal>} tags of one subtype's ore dictionary names. */
    static Set<String> oreTagsOf(Set<String> oreNames) {
        Set<String> out = new LinkedHashSet<>();
        for (String name : oreNames) out.add(org.kylepitcock.legacyconnector.v1_7_10.bridge.OreDictBridge.tagFor(name).toString());
        return out;
    }

    private static void tag(Map<String, Set<String>> tags, String tag, String id) {
        tags.computeIfAbsent(tag, k -> new LinkedHashSet<>()).add(id);
    }

    /** @param metas the block metadata the modern block holds, or null for all of them */
    private static void tagBlock(Block b, String id, Map<String, Set<String>> tags, Set<Integer> metas) {
        String tool = null;
        int level = Integer.MAX_VALUE;
        // the harvest rule can depend on the state (a mod's getHarvestTool override): the tool of the first state that has one, the lowest level of that tool
        for (int meta = 0; meta < 16; meta++) {
            if (metas != null && !metas.contains(meta)) continue;
            IBlockState state;
            try {
                state = b.getStateFromMeta(meta);
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            if (state == null) continue;
            String t = b.getHarvestTool(state);
            if (t == null) continue;
            if (tool == null) tool = t;
            if (tool.equals(t)) level = Math.min(level, Math.max(0, b.getHarvestLevel(state)));
        }
        // 1.12 asked the material: modern shears and hoes ask the leaves tag (mineable/hoe includes it)
        if (b.getMaterialLegacy() == legacyconnector.v1_12_2.net.minecraft.block.material.Material.LEAVES) {
            tags.computeIfAbsent("minecraft:leaves", k -> new LinkedHashSet<>()).add(id);
            if (tool == null) return;
        }
        if (tool == null) {
            if (b.getMaterialLegacy() == null || b.getMaterialLegacy().isToolNotRequired()) return;
            tool = "pickaxe";
            level = 0;
        }
        String mineable = switch (tool) {
            case "pickaxe" -> "minecraft:mineable/pickaxe";
            case "axe" -> "minecraft:mineable/axe";
            case "shovel" -> "minecraft:mineable/shovel";
            case "hoe" -> "minecraft:mineable/hoe";
            default -> null;
        };
        if (mineable != null) tags.computeIfAbsent(mineable, k -> new LinkedHashSet<>()).add(id);
        if (mineable != null && level >= 1) tags.computeIfAbsent(TIERS[Math.min(level, 3)], k -> new LinkedHashSet<>()).add(id);
    }

    /**
     * The item tags the modern enchantments are bound to (vanilla's enchantments name {@code #minecraft:enchantable/sword} and the like, not item classes):
     * legacy swords, tools and armor join them, so Sharpness, Efficiency, Unbreaking, Protection... apply to them as they did in 1.12.
     */
    private static void contributeItems(Map<String, Supplier<byte[]>> out, Map<String, Set<String>> tags) {
        for (var item : ItemBridge1122.modItems()) {
            var variants = ItemBridge1122.variants(item);
            if (variants == null || variants.isEmpty()) continue;
            String[] groups;
            if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemSword) {
                groups = new String[] {"minecraft:swords", "minecraft:enchantable/sword", "minecraft:enchantable/weapon", "minecraft:enchantable/sharp_weapon",
                        "minecraft:enchantable/fire_aspect", "minecraft:enchantable/durability"};
            } else if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemAxe) {
                groups = new String[] {"minecraft:axes", "minecraft:enchantable/weapon", "minecraft:enchantable/sharp_weapon", "minecraft:enchantable/mining",
                        "minecraft:enchantable/mining_loot", "minecraft:enchantable/durability"};
            } else if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemPickaxe) {
                groups = new String[] {"minecraft:pickaxes", "minecraft:enchantable/mining", "minecraft:enchantable/mining_loot", "minecraft:enchantable/durability"};
            } else if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemSpade) {
                groups = new String[] {"minecraft:shovels", "minecraft:enchantable/mining", "minecraft:enchantable/mining_loot", "minecraft:enchantable/durability"};
            } else if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemHoe) {
                groups = new String[] {"minecraft:hoes", "minecraft:enchantable/mining", "minecraft:enchantable/mining_loot", "minecraft:enchantable/durability"};
            } else if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemArmor armor && armor.getEquipmentSlot() != null) {
                String slot = switch (armor.getEquipmentSlot()) {
                    case HEAD -> "head";
                    case CHEST -> "chest";
                    case LEGS -> "leg";
                    case FEET -> "foot";
                    default -> null;
                };
                if (slot == null) continue;
                groups = new String[] {"minecraft:" + slot + "_armor", "minecraft:enchantable/" + slot + "_armor", "minecraft:enchantable/armor",
                        "minecraft:enchantable/equippable", "minecraft:enchantable/durability"};
            } else if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemBow) {
                // Power, Punch, Flame and Infinity: a mod's bow could not be enchanted at all
                groups = new String[] {"minecraft:enchantable/bow", "minecraft:enchantable/durability"};
            } else if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFishingRod) {
                groups = new String[] {"minecraft:enchantable/fishing", "minecraft:enchantable/durability"};
            } else {
                continue;
            }
            for (var modern : variants.values()) {
                String id = BuiltInRegistries.ITEM.getKey(modern).toString();
                for (String g : groups) tags.computeIfAbsent(g, k -> new LinkedHashSet<>()).add(id);
            }
        }
        for (var e : tags.entrySet()) {
            String[] rl = e.getKey().split(":");
            JsonObject json = new JsonObject();
            json.addProperty("replace", false);
            JsonArray values = new JsonArray();
            e.getValue().forEach(values::add);
            json.add("values", values);
            byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
            out.put("data/" + rl[0] + "/tags/item/" + rl[1] + ".json", () -> bytes);
        }
    }
}
