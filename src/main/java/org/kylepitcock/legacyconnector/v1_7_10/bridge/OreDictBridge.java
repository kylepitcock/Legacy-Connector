package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_7_10.net.minecraft.init.Blocks;
import legacyconnector.v1_7_10.net.minecraft.init.Items;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Ore dictionary names <-> modern item tags. {@code ingotCopper} is {@code c:ingots/copper}, the NeoForge common
 * tag convention, so legacy recipes accept copper from vanilla and from modern mods, and legacy items become
 * usable in modern recipes that use the tag.
 */
public final class OreDictBridge {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/OreDictionary");
    private static final Map<String, String> PREFIXES = new LinkedHashMap<>();
    private static final Map<String, String> SPECIAL = new LinkedHashMap<>();

    static {
        PREFIXES.put("ingot", "c:ingots/");
        PREFIXES.put("nugget", "c:nuggets/");
        PREFIXES.put("ore", "c:ores/");
        PREFIXES.put("dust", "c:dusts/");
        PREFIXES.put("gem", "c:gems/");
        PREFIXES.put("block", "c:storage_blocks/");
        PREFIXES.put("plate", "c:plates/");
        PREFIXES.put("gear", "c:gears/");
        PREFIXES.put("rod", "c:rods/");
        PREFIXES.put("dye", "c:dyes/");
        PREFIXES.put("crop", "c:crops/");
        PREFIXES.put("seed", "c:seeds/");
        PREFIXES.put("raw", "c:raw_materials/");
        SPECIAL.put("logWood", "minecraft:logs");
        SPECIAL.put("plankWood", "minecraft:planks");
        SPECIAL.put("slabWood", "minecraft:wooden_slabs");
        SPECIAL.put("stairWood", "minecraft:wooden_stairs");
        SPECIAL.put("stickWood", "c:rods/wooden");
        SPECIAL.put("treeSapling", "minecraft:saplings");
        SPECIAL.put("treeLeaves", "minecraft:leaves");
        SPECIAL.put("blockWool", "minecraft:wool");
        SPECIAL.put("stone", "c:stones");
        SPECIAL.put("cobblestone", "c:cobblestones");
        SPECIAL.put("sand", "c:sands");
        SPECIAL.put("sandstone", "c:sandstone/blocks");
        SPECIAL.put("blockGlass", "c:glass_blocks");
        SPECIAL.put("paneGlass", "c:glass_panes");
        SPECIAL.put("chestWood", "c:chests/wooden");
        SPECIAL.put("slimeball", "c:slime_balls");
        SPECIAL.put("enderpearl", "c:ender_pearls");
        SPECIAL.put("string", "c:strings");
        SPECIAL.put("gunpowder", "c:gunpowders");
        SPECIAL.put("leather", "c:leathers");
        SPECIAL.put("feather", "c:feathers");
        SPECIAL.put("bone", "c:bones");
        SPECIAL.put("egg", "c:eggs");
        SPECIAL.put("obsidian", "c:obsidians");
        SPECIAL.put("glowstone", "c:storage_blocks/glowstone");
        SPECIAL.put("record", "minecraft:music_discs");
        SPECIAL.put("craftingTableWood", "c:player_workstations/crafting_tables");
        // vanilla names the prefix rule cannot reach; from Retromod's forge-ore-dictionary.tsv (MIT), every tag checked in NeoForge 21.1 / vanilla 1.21.1
        SPECIAL.put("doorWood", "minecraft:wooden_doors");
        SPECIAL.put("fenceWood", "c:fences/wooden");
        SPECIAL.put("fenceGateWood", "c:fence_gates/wooden");
        SPECIAL.put("wool", "minecraft:wool");
        SPECIAL.put("ingotBrick", "c:bricks/normal");
        SPECIAL.put("ingotBrickNether", "c:bricks/nether");
        SPECIAL.put("sugarcane", "c:crops/sugar_cane");
        SPECIAL.put("blockCactus", "c:crops/cactus");
        SPECIAL.put("dye", "c:dyes");
        SPECIAL.put("netherStar", "c:nether_stars");
        SPECIAL.put("gravel", "c:gravels");
        SPECIAL.put("netherrack", "c:netherracks");
        SPECIAL.put("endstone", "c:end_stones");
        SPECIAL.put("workbench", "c:player_workstations/crafting_tables");
        SPECIAL.put("blockGlassColorless", "c:glass_blocks/colorless");
        SPECIAL.put("paneGlassColorless", "c:glass_panes/colorless");
        SPECIAL.put("chest", "c:chests");
        SPECIAL.put("chestEnder", "c:chests/ender");
        SPECIAL.put("chestTrapped", "c:chests/trapped");
    }

    private OreDictBridge() {}

    /** Tag for an ore dictionary name; unknown conventions get a private {@code legacyconnector:oredict/...} tag. */
    public static ResourceLocation tagFor(String oreName) {
        String special = SPECIAL.get(oreName);
        if (special != null) return ResourceLocation.parse(special);
        for (var e : PREFIXES.entrySet()) {
            String p = e.getKey();
            if (oreName.length() > p.length() && oreName.startsWith(p) && Character.isUpperCase(oreName.charAt(p.length()))) {
                return ResourceLocation.parse(e.getValue() + snake(oreName.substring(p.length())));
            }
        }
        return ResourceLocation.fromNamespaceAndPath("legacyconnector", "oredict/" + snake(oreName));
    }

    static String snake(String camel) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < camel.length(); i++) {
            char c = camel.charAt(i);
            if (Character.isUpperCase(c) && i > 0 && camel.charAt(i - 1) != '_') sb.append('_');
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString().replaceAll("[^a-z0-9_./-]", "_");
    }

    /** Reverse of {@link #tagFor} for tags that follow a known convention. */
    static String oreNameFor(ResourceLocation tag) {
        for (var e : SPECIAL.entrySet()) if (e.getValue().equals(tag.toString())) return e.getKey();
        String s = tag.toString();
        for (var e : PREFIXES.entrySet()) {
            if (s.startsWith(e.getValue()) && s.length() > e.getValue().length()) {
                String rest = s.substring(e.getValue().length());
                if (rest.contains("/")) return null;
                StringBuilder sb = new StringBuilder(e.getKey());
                for (String part : rest.split("_")) if (!part.isEmpty()) sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
                return sb.toString();
            }
        }
        return null;
    }

    public static void onRegister(String name, ItemStack stack) {
    }

    /**
     * Once tags are bound: the blocks of the game and of modern mods tagged as an ore ({@code c:ores/copper}) are registered under
     * the legacy ore names mods already use. {@code getOres} answered them all along, but a mod that keeps its own list from
     * {@code OreRegisterEvent} (and the names it replayed at init) never heard of them: IC2's scanner and miner passed by copper ore.
     */
    public static synchronized void publishModernOres() {
        if (org.kylepitcock.legacyconnector.core.LegacyMods.ordered().stream()
                .noneMatch(m -> m.version.equals("1.7.10") || m.version.equals("1.6.4") || m.version.equals("1.5.2") || m.version.equals("1.4.7"))) return;
        int added = 0;
        for (String name : OreDictionary.getOreNames()) {
            if (!name.startsWith("ore") || name.length() < 4 || !Character.isUpperCase(name.charAt(3))) continue;
            try {
                var tagged = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, tagFor(name)));
                if (tagged.isEmpty()) continue;
                for (var holder : tagged.get()) {
                    // legacy mods register their own items themselves
                    if (!(holder.value() instanceof net.minecraft.world.item.BlockItem)
                            || holder.value() instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyItemHolder) continue;
                    ItemStack stack = ItemStack.mcc$wrap(new net.minecraft.world.item.ItemStack(holder.value()));
                    if (stack == null || registered(name, stack)) continue;
                    OreDictionary.registerOre(name, stack);
                    added++;
                }
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Modern ores could not be registered as {}", name, e);
            }
        }
        if (added > 0) LOG.info("Registered {} modern ore block(s) in the legacy ore dictionary", added);
    }

    private static boolean registered(String name, ItemStack stack) {
        List<ItemStack> list = OreDictionary.mcc$registrations().get(name);
        if (list != null) for (ItemStack s : list) if (OreDictionary.itemMatches(s, stack, false)) return true;
        return false;
    }

    /** Modern items carrying the tag for {@code oreName} (only once tags are bound, i.e. in a running world). */
    public static List<ItemStack> modernItemsFor(String oreName) {
        List<ItemStack> out = new ArrayList<>();
        TagKey<Item> key = TagKey.create(Registries.ITEM, tagFor(oreName));
        BuiltInRegistries.ITEM.getTag(key).ifPresent(set -> {
            for (var holder : set) {
                ItemStack s = ItemStack.mcc$wrap(new net.minecraft.world.item.ItemStack(holder));
                if (s != null) out.add(s);
            }
        });
        return out;
    }

    public static Set<String> modernNamesFor(ItemStack stack) {
        Set<String> out = new LinkedHashSet<>();
        stack.mcc$modern().getTags().forEach(t -> {
            String name = oreNameFor(t.location());
            if (name != null) out.add(name);
        });
        return out;
    }

    /** The default vanilla entries Forge 1.7.10 registered itself, so legacy lookups during init see vanilla items. */
    public static void registerVanillaDefaults() {
        int w = OreDictionary.WILDCARD_VALUE;
        reg("logWood", new ItemStack(Blocks.log, 1, w), new ItemStack(Blocks.log2, 1, w));
        reg("plankWood", new ItemStack(Blocks.planks, 1, w));
        reg("slabWood", new ItemStack(Blocks.wooden_slab, 1, w));
        reg("stairWood", new ItemStack(Blocks.oak_stairs), new ItemStack(Blocks.spruce_stairs), new ItemStack(Blocks.birch_stairs),
                new ItemStack(Blocks.jungle_stairs), new ItemStack(Blocks.acacia_stairs), new ItemStack(Blocks.dark_oak_stairs));
        reg("stickWood", new ItemStack(Items.stick));
        reg("treeSapling", new ItemStack(Blocks.sapling, 1, w));
        reg("treeLeaves", new ItemStack(Blocks.leaves, 1, w), new ItemStack(Blocks.leaves2, 1, w));
        reg("oreGold", new ItemStack(Blocks.gold_ore));
        reg("oreIron", new ItemStack(Blocks.iron_ore));
        reg("oreLapis", new ItemStack(Blocks.lapis_ore));
        reg("oreDiamond", new ItemStack(Blocks.diamond_ore));
        reg("oreRedstone", new ItemStack(Blocks.redstone_ore));
        reg("oreEmerald", new ItemStack(Blocks.emerald_ore));
        reg("oreQuartz", new ItemStack(Blocks.quartz_ore));
        reg("oreCoal", new ItemStack(Blocks.coal_ore));
        reg("ingotIron", new ItemStack(Items.iron_ingot));
        reg("ingotGold", new ItemStack(Items.gold_ingot));
        reg("gemDiamond", new ItemStack(Items.diamond));
        reg("gemEmerald", new ItemStack(Items.emerald));
        reg("gemQuartz", new ItemStack(Items.quartz));
        reg("gemLapis", new ItemStack(Items.dye, 1, 4));
        reg("dustRedstone", new ItemStack(Items.redstone));
        reg("dustGlowstone", new ItemStack(Items.glowstone_dust));
        reg("glowstone", new ItemStack(Blocks.glowstone));
        reg("cropWheat", new ItemStack(Items.wheat));
        reg("cropPotato", new ItemStack(Items.potato));
        reg("cropCarrot", new ItemStack(Items.carrot));
        reg("stone", new ItemStack(Blocks.stone));
        reg("cobblestone", new ItemStack(Blocks.cobblestone));
        reg("sandstone", new ItemStack(Blocks.sandstone, 1, w));
        reg("sand", new ItemStack(Blocks.sand, 1, w));
        reg("slimeball", new ItemStack(Items.slime_ball));
        reg("blockIron", new ItemStack(Blocks.iron_block));
        reg("blockGold", new ItemStack(Blocks.gold_block));
        reg("blockDiamond", new ItemStack(Blocks.diamond_block));
        reg("blockEmerald", new ItemStack(Blocks.emerald_block));
        reg("blockRedstone", new ItemStack(Blocks.redstone_block));
        reg("blockLapis", new ItemStack(Blocks.lapis_block));
        reg("blockGlass", new ItemStack(Blocks.glass));
        reg("paneGlass", new ItemStack(Blocks.glass_pane));
        reg("chestWood", new ItemStack(Blocks.chest));
        String[] dyes = {"Black", "Red", "Green", "Brown", "Blue", "Purple", "Cyan", "LightGray", "Gray", "Pink", "Lime", "Yellow", "LightBlue",
                "Magenta", "Orange", "White"};
        for (int i = 0; i < 16; i++) reg("dye" + dyes[i], new ItemStack(Items.dye, 1, i));
    }

    private static void reg(String name, ItemStack... stacks) {
        for (ItemStack s : stacks) OreDictionary.registerOre(name, s);
    }

    static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
