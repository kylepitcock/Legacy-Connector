package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.kylepitcock.legacyconnector.core.registry.LegacyRegistrar;
import org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block;
import org.kylepitcock.legacyconnector.v1_12_2.adapter.SubtypeBlock1122;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A 1.12.2 legacy block is one modern block with a {@code meta} property, so a block tag can only name all its subtypes at once. An ore
 * block holding nine metals (Thermal Foundation) could therefore not be in {@code c:ores/copper} for copper alone. A block whose ore subtypes
 * need different block tags (ore dictionary names, the ground they sit in, harvest tool and level) is split here into one modern block per
 * group of subtypes with the same tags: the first group stays the original block {@code mod:name} (its id, item and every saved state of its
 * own metadata stay valid), the others are {@code mod:name_<lowest stack metadata of the group>}. Each is a {@link SubtypeBlock1122}, still
 * the same legacy block behind it with the same META property, so the legacy contract (states, tile-less drops, pick block, world
 * generation by metadata, the item forms) does not change; {@link #canonical} sends a state to the block that holds its metadata.
 *
 * <p>Saved worlds: the original block keeps all sixteen metadata values, so a chunk saved before the split loads as before and
 * {@link #normalize} moves its states of the other subtypes into their blocks as the chunk becomes a level chunk (same legacy block and
 * metadata: no block updates, no light or shape change).
 *
 * <p>Only blocks of exactly the plain adapter class (no tile entity, no fluid) with an ItemBlock and ore dictionary {@code ore*} entries
 * are considered.
 */
public final class SubtypeBlocks1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Blocks");

    /**
     * One modern block of a legacy block.
     *
     * @param itemMetas the stack metadata it holds, or null for all of them (a block that is not split)
     * @param blockMetas the block metadata of those, or null for all
     */
    public record Part(net.minecraft.world.level.block.Block block, Set<Integer> itemMetas, Set<Integer> blockMetas) {}

    private static final Map<Block, List<Part>> SPLIT = new IdentityHashMap<>();
    /** Per block (the original, and its deepslate twin): the block that holds each metadata now, null where it stays. */
    private static final Map<net.minecraft.world.level.block.Block, net.minecraft.world.level.block.Block[]> MOVES = new ConcurrentHashMap<>();
    private static boolean listening;

    private SubtypeBlocks1122() {}

    /** The modern blocks that hold the states of a legacy block: one for most, several for a split block (the original first). */
    public static List<Part> parts(Block legacy) {
        List<Part> split = SPLIT.get(legacy);
        if (split != null) return split;
        var modern = BlockBridge1122.modern(legacy);
        return modern == null ? List.of() : List.of(new Part(modern, null, null));
    }

    /** Every split block's parts, original first. */
    public static Collection<List<Part>> splits() {
        return SPLIT.values();
    }

    public static boolean isSplit(Block legacy) {
        return SPLIT.containsKey(legacy);
    }

    /** The state moved into the block that holds its metadata now (the state itself when its block is not split or holds it). */
    public static BlockState canonical(BlockState state) {
        if (MOVES.isEmpty()) return state;
        var moves = MOVES.get(state.getBlock());
        if (moves == null) return state;
        int meta = state.getValue(Legacy1122Block.META);
        var to = moves[meta];
        return to == null ? state : to.defaultBlockState().setValue(Legacy1122Block.META, meta);
    }

    /** The block metadata a stack metadata places. */
    static int blockMeta(Item item, int itemMeta) {
        return item.getMetadata(itemMeta) & 15;
    }

    /**
     * Groups stack metadata by key; the group of {@code first} comes first, the others in order of their lowest metadata.
     *
     * @param keys stack metadata (ascending) to the key of the tags its block must have
     */
    static List<List<Integer>> groups(Map<Integer, String> keys, int first) {
        Map<String, List<Integer>> byKey = new LinkedHashMap<>();
        byKey.computeIfAbsent(keys.get(first), k -> new ArrayList<>());
        for (var e : new java.util.TreeMap<>(keys).entrySet()) byKey.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        return new ArrayList<>(byKey.values());
    }

    /** The tags a subtype's block needs: its ore names, ground, and harvest tool and level. */
    private static String key(Block legacy, Item item, int itemMeta, Map<Integer, Set<String>> ores) {
        Set<String> names = TwinOres1122.namesOf(ores, itemMeta);
        String ground = TwinOres1122.ground(legacy, item, itemMeta, names);
        String tool = null;
        int level = 0;
        try {
            var state = legacy.getStateFromMeta(blockMeta(item, itemMeta));
            tool = legacy.getHarvestTool(state);
            level = Math.max(0, legacy.getHarvestLevel(state));
        } catch (RuntimeException | LinkageError e) {
            // a harvest rule that needs a world: the subtype has the material's default
        }
        return new TreeSet<>(ToolTags1122.oreTagsOf(names)) + "|" + (ground == null ? "stone" : ground) + "|" + tool + "|" + (tool == null ? 0 : level);
    }

    /** After postInit, before the deepslate variants: the ore dictionary is complete, the items are registered with all their subtypes. */
    public static synchronized void register() {
        var entries = TwinOres1122.oreEntries();
        List<Block> blocks = BlockBridge1122.modBlocks();
        for (Block legacy : blocks) {
            try {
                split(legacy, entries.get(legacy));
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("1.12.2 subtype blocks: {} not split: {}", legacy.getRegistryName(), e.toString());
            }
        }
        if (!SPLIT.isEmpty()) {
            LOG.info("1.12.2 subtype blocks: {} ore block(s) split by the tags of their subtypes: {}", SPLIT.size(), SPLIT.entrySet().stream()
                    .map(e -> BuiltInRegistries.BLOCK.getKey(e.getValue().get(0).block()) + " -> " + e.getValue().size()).sorted().limit(40).toList());
        }
    }

    private static void split(Block legacy, Map<Integer, Set<String>> ores) {
        var base = BlockBridge1122.modern(legacy);
        if (ores == null || base == null || base.getClass() != Legacy1122Block.class) return;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(base);
        if ("minecraft".equals(id.getNamespace()) || "legacyconnector".equals(id.getNamespace())) return;
        Item item = ItemBridge1122.itemOf(legacy);
        if (item == null) return;
        var variants = ItemBridge1122.variants(item);
        if (variants == null || variants.size() < 2) return;
        Map<Integer, String> keys = new LinkedHashMap<>();
        for (int meta : variants.keySet()) keys.put(meta, key(legacy, item, meta, ores));
        int first = variants.keySet().iterator().next();
        List<List<Integer>> groups = groups(keys, first);
        if (groups.size() < 2) return;
        // a block metadata that two groups both place (an ItemBlock mapping several stacks to one state) cannot belong to one block
        Map<Integer, Integer> groupOf = new java.util.HashMap<>();
        List<Set<Integer>> blockMetas = new ArrayList<>();
        for (int g = 0; g < groups.size(); g++) {
            Set<Integer> metas = new LinkedHashSet<>();
            for (int m : groups.get(g)) {
                int bm = blockMeta(item, m);
                Integer was = groupOf.put(bm, g);
                if (was != null && was != g) {
                    LOG.info("1.12.2 subtype blocks: {} keeps one block (its stack metadata share block metadata {})", id, bm);
                    return;
                }
                metas.add(bm);
            }
            blockMetas.add(metas);
        }
        List<ResourceLocation> ids = new ArrayList<>();
        for (int g = 1; g < groups.size(); g++) {
            ResourceLocation partId = id.withSuffix("_" + groups.get(g).get(0));
            if (BuiltInRegistries.BLOCK.containsKey(partId) || ids.contains(partId)) {
                LOG.info("1.12.2 subtype blocks: {} keeps one block ({} is taken)", id, partId);
                return;
            }
            ids.add(partId);
        }
        List<Part> parts = new ArrayList<>();
        parts.add(new Part(base, Set.copyOf(groups.get(0)), Set.copyOf(blockMetas.get(0))));
        net.minecraft.world.level.block.Block[] moves = new net.minecraft.world.level.block.Block[16];
        for (int g = 1; g < groups.size(); g++) {
            var part = new SubtypeBlock1122(legacy, BlockBehaviour.Properties.ofFullCopy(base));
            if (LegacyRegistrar.register(BuiltInRegistries.BLOCK, ids.get(g - 1), (net.minecraft.world.level.block.Block) part) != part) continue;
            var own = variants.get(groups.get(g).get(0));
            if (own != null) net.minecraft.world.item.Item.BY_BLOCK.put(part, own);
            parts.add(new Part(part, Set.copyOf(groups.get(g)), Set.copyOf(blockMetas.get(g))));
            for (int bm : blockMetas.get(g)) moves[bm] = part;
        }
        if (parts.size() < 2) return;
        SPLIT.put(legacy, List.copyOf(parts));
        MOVES.put(base, moves);
    }

    /** After the deepslate variants exist: their states move the same way, and saved worlds are converted as their chunks load. */
    public static synchronized void finish() {
        for (var e : SPLIT.entrySet()) {
            var parts = e.getValue();
            var baseTwin = TwinOres1122.of(parts.get(0).block());
            if (baseTwin == null) continue;
            net.minecraft.world.level.block.Block[] moves = new net.minecraft.world.level.block.Block[16];
            Item item = ItemBridge1122.itemOf(e.getKey());
            for (int i = 1; i < parts.size(); i++) {
                var twin = TwinOres1122.of(parts.get(i).block());
                if (twin == null || item == null) continue;
                for (int itemMeta : parts.get(i).itemMetas()) {
                    if (twin.metas().isEmpty() || twin.metas().contains(itemMeta)) moves[blockMeta(item, itemMeta)] = twin.block();
                }
            }
            MOVES.put(baseTwin.block(), moves);
        }
        if (MOVES.isEmpty() || listening) return;
        listening = true;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Load ev) -> {
            if (ev.getLevel() instanceof ServerLevel && ev.getChunk() instanceof LevelChunk chunk) normalize(chunk);
        });
    }

    /** A state that sits in a block that no longer holds its metadata. */
    private static boolean misplaced(BlockState s) {
        var moves = MOVES.get(s.getBlock());
        return moves != null && moves[s.getValue(Legacy1122Block.META)] != null;
    }

    private static int failures;

    /**
     * Moves the chunk's states of split blocks into the block that holds their metadata (worlds saved before the split). Runs on the
     * server thread as the chunk becomes a level chunk, before anything ticks it or a client sees it; the section is written directly. These
     * blocks have no tile entity. Sections whose palette holds no such state are skipped.
     */
    static void normalize(LevelChunk chunk) {
        try {
            LevelChunkSection[] sections = chunk.getSections();
            int changed = 0;
            for (int i = 0; i < sections.length; i++) {
                LevelChunkSection section = sections[i];
                if (section.hasOnlyAir() || !section.maybeHas(SubtypeBlocks1122::misplaced)) continue;
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            BlockState s = section.getBlockState(x, y, z);
                            if (!misplaced(s)) continue;
                            section.setBlockState(x, y, z, canonical(s), false);
                            changed++;
                        }
                    }
                }
            }
            if (changed > 0) {
                chunk.setUnsaved(true);
                LOG.debug("Chunk {}: {} ore block state(s) moved to their subtype blocks", chunk.getPos(), changed);
            }
        } catch (RuntimeException | LinkageError e) {
            if (failures++ < 5) LOG.warn("Subtype blocks of chunk {} not converted", chunk.getPos(), e);
        }
    }
}
