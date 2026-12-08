package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.material.Material;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemBlock;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraftforge.oredict.OreDictionary;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.kylepitcock.legacyconnector.core.registry.LegacyRegistrar;
import org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block;
import org.kylepitcock.legacyconnector.v1_12_2.adapter.TwinOreBlock1122;
import org.kylepitcock.legacyconnector.v1_12_2.adapter.TwinOreItem1122;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Deepslate variants of 1.12.2 mod ores, which 1.12 never had: a real block and item per ore in the mod's own namespace ({@code <ore>_deepslate}),
 * standing for the same legacy block and metadata (hardness rules, drops, ore dictionary, legacy machines). World generation that writes the ore
 * into deepslate places the variant. Made after postInit, when the ore dictionary says which blocks and metadata are ores.
 */
public final class TwinOres1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/WorldGen");

    /**
     * One ore block's variant.
     *
     * @param items stack metadata to the variant's item (empty for a block without an ItemBlock)
     * @param metas the stack metadata that are ores
     * @param oreNames the ore dictionary names of those
     */
    public record Twin(Block legacy, Legacy1122Block base, Legacy1122Block block, Map<Integer, net.minecraft.world.item.Item> items,
            Set<Integer> metas, Set<String> oreNames) {}

    private static final Map<net.minecraft.world.level.block.Block, Twin> BY_BASE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<net.minecraft.world.item.Item, net.minecraft.world.item.Item> ITEMS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final List<Twin> TWINS = new java.util.concurrent.CopyOnWriteArrayList<>();

    private TwinOres1122() {}

    public static List<Twin> all() {
        return TWINS;
    }

    /** The variant of a base ore's item, or null. */
    public static net.minecraft.world.item.Item twinItem(net.minecraft.world.item.Item base) {
        return ITEMS.get(base);
    }

    public static Twin of(net.minecraft.world.level.block.Block base) {
        return BY_BASE.get(base);
    }

    /** The state world generation places for an ore written into deepslate: the variant's, or the state itself. */
    public static BlockState inDeepslate(BlockState state) {
        Twin t = BY_BASE.get(state.getBlock());
        if (t == null) return state;
        int meta = state.getValue(Legacy1122Block.META);
        try {
            if (!t.metas().isEmpty() && !t.metas().contains(t.legacy().damageDropped(t.legacy().getStateFromMeta(meta)))) return state;
        } catch (RuntimeException | LinkageError e) {
            return state;
        }
        return t.block().defaultBlockState().setValue(Legacy1122Block.META, meta);
    }

    /** Variant blocks removed in the current tick, per level and position. */
    private record Removed(net.minecraft.world.level.Level level, long pos) {}

    private static final Map<Removed, Map.Entry<Long, net.minecraft.world.level.block.Block>> REMOVED = new java.util.concurrent.ConcurrentHashMap<>();
    private static boolean listening;

    public static void removed(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.Block twin) {
        long now = level.getGameTime();
        if (REMOVED.size() > 256) REMOVED.values().removeIf(e -> e.getKey() != now);
        REMOVED.put(new Removed(level, pos.asLong()), Map.entry(now, twin));
    }

    /** An item entity of the stone ore's item appearing where the variant was just mined is the variant's. */
    private static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (REMOVED.isEmpty() || event.loadedFromDisk() || !(event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity entity)) return;
        var twin = ITEMS.get(entity.getItem().getItem());
        if (!(twin instanceof net.minecraft.world.item.BlockItem item)) return;
        var removed = REMOVED.get(new Removed(event.getLevel(), entity.blockPosition().asLong()));
        if (removed == null || removed.getKey() != event.getLevel().getGameTime() || removed.getValue() != item.getBlock()) return;
        var stack = entity.getItem();
        entity.setItem(new net.minecraft.world.item.ItemStack(twin.builtInRegistryHolder(), stack.getCount(), stack.getComponentsPatch()));
    }

    public static synchronized void register() {
        if (!listening) {
            listening = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(TwinOres1122::onJoin);
        }
        // block -> metadata that the ore dictionary lists as stone-hosted ores (WILDCARD for all), and the names
        Map<Block, Set<Integer>> metas = new IdentityHashMap<>();
        Map<Block, Set<String>> names = new IdentityHashMap<>();
        for (var e : OreDictionary.mcc$registrations().entrySet()) {
            String name = e.getKey();
            if (!isOreEntry(name)) continue;
            for (ItemStack s : e.getValue()) {
                if (s == null || s.isEmpty() || !(s.getItem() instanceof ItemBlock ib) || ib.getBlock() == null) continue;
                metas.computeIfAbsent(ib.getBlock(), k -> new LinkedHashSet<>()).add(s.getMetadata());
                names.computeIfAbsent(ib.getBlock(), k -> new LinkedHashSet<>()).add(name);
            }
        }
        for (Block block : BlockBridge1122.modBlocks()) {
            try {
                var base = BlockBridge1122.modern(block);
                if (base == null || base.getClass() != Legacy1122Block.class || BY_BASE.containsKey(base)) continue;
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(base);
                if ("minecraft".equals(id.getNamespace()) || "legacyconnector".equals(id.getNamespace())) continue;
                if (foreignHost(id.getPath()) || !metas.containsKey(block) && !oreNamed(id.getPath())) continue;
                if (block.getMaterialLegacy() != Material.ROCK || !block.getDefaultState().isFullCube()) continue;
                register(block, (Legacy1122Block) base, id, metas.getOrDefault(block, Set.of()), names.getOrDefault(block, Set.of()));
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("No deepslate variant for {}: {}", block.getRegistryName(), e.toString());
            }
        }
        if (!TWINS.isEmpty()) LOG.info("1.12.2 deepslate ore variants: {} blocks ({} items): {}", TWINS.size(), ITEMS.size(),
                TWINS.stream().map(t -> BuiltInRegistries.BLOCK.getKey(t.block()).toString()).sorted().limit(40).toList());
    }

    private static void register(Block legacy, Legacy1122Block base, ResourceLocation id, Set<Integer> listed, Set<String> oreNames) {
        ResourceLocation twinId = id.withSuffix("_deepslate");
        if (BuiltInRegistries.BLOCK.containsKey(twinId)) return;
        BlockBehaviour.Properties p = BlockBehaviour.Properties.ofFullCopy(base).sound(SoundType.DEEPSLATE);
        float hardness = base.defaultDestroyTime();
        if (hardness > 0) p.destroyTime(hardness * 1.5F);
        Legacy1122Block twin = new TwinOreBlock1122(legacy, p);
        if (LegacyRegistrar.register(BuiltInRegistries.BLOCK, twinId, (net.minecraft.world.level.block.Block) twin) != twin) return;
        Set<Integer> metas = listed.contains(OreDictionary.WILDCARD_VALUE) ? Set.of() : Set.copyOf(listed);
        Map<Integer, net.minecraft.world.item.Item> items = new LinkedHashMap<>();
        Item item = ItemBridge1122.itemOf(legacy);
        if (item != null) {
            for (var v : ItemBridge1122.variants(item).entrySet()) {
                if (!metas.isEmpty() && !metas.contains(v.getKey())) continue;
                ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(v.getValue()).withSuffix("_deepslate");
                if (BuiltInRegistries.ITEM.containsKey(itemId)) continue;
                var modern = new TwinOreItem1122(item, v.getKey(), twin, ItemBridge1122.properties(item));
                LegacyRegistrar.register(BuiltInRegistries.ITEM, itemId, (net.minecraft.world.item.Item) modern);
                items.put(v.getKey(), modern);
                ITEMS.put(v.getValue(), modern);
            }
            if (!items.isEmpty()) net.minecraft.world.item.Item.BY_BLOCK.put(twin, items.values().iterator().next());
        }
        Twin t = new Twin(legacy, base, twin, items, metas, Set.copyOf(oreNames));
        TWINS.add(t);
        BY_BASE.put(base, t);
    }

    /** {@code oreCopper}, not the nether and end variants (their host rock is never deepslate). */
    private static boolean isOreEntry(String name) {
        return name.length() > 3 && name.startsWith("ore") && Character.isUpperCase(name.charAt(3))
                && !name.startsWith("oreNether") && !name.startsWith("oreEnd");
    }

    private static boolean foreignHost(String path) {
        return path.contains("nether") || path.startsWith("end_") || path.contains("_end") || path.contains("deepslate");
    }

    private static boolean oreNamed(String path) {
        for (String word : path.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (word.equals("ore") || word.equals("ores") || word.equals("oreblock")) return true;
        }
        return false;
    }
}
