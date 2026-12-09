package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraft.world.biome.Biome;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Biomes changed at run time. 1.12 mods change them by writing into the array {@code Chunk.getBiomeArray()} returns (a spreading
 * infestation or taint biome, a terraformer, a purifier), usually without telling anyone. A loaded server chunk therefore hands out one
 * array per tick, and at the end of the tick the columns that differ are written into the modern chunk, which is saved and sent to the
 * players again, as {@code /fillbiome} does. A modern biome covers 4x4 columns: a changed column changes its whole cell.
 */
public final class ChunkBiomes1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Biomes1122");

    private record View(ServerLevel level, byte[] array, byte[] before) {}

    private static final Map<LevelChunk, View> VIEWS = new IdentityHashMap<>();
    private static boolean listening;

    private ChunkBiomes1122() {}

    /** The chunk's biome array for this tick, made by {@code read} the first time. */
    public static synchronized byte[] array(ServerLevel level, LevelChunk chunk, Supplier<byte[]> read) {
        View view = VIEWS.get(chunk);
        if (view == null) {
            if (!listening) {
                listening = true;
                NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> flush());
            }
            byte[] array = read.get();
            view = new View(level, array, array.clone());
            VIEWS.put(chunk, view);
        }
        return view.array();
    }

    /** Writes every changed array into its chunk. */
    public static synchronized void flush() {
        if (VIEWS.isEmpty()) return;
        Map<ServerLevel, List<net.minecraft.world.level.chunk.ChunkAccess>> changed = new IdentityHashMap<>();
        VIEWS.forEach((chunk, view) -> {
            try {
                int[] cells = changedCells(view.before(), view.array());
                if (cells != null && write(view.level(), chunk, cells)) changed.computeIfAbsent(view.level(), k -> new ArrayList<>()).add(chunk);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Could not change the biomes of the chunk at {}: {}", chunk.getPos(), e.toString());
            }
        });
        VIEWS.clear();
        changed.forEach((level, chunks) -> level.getChunkSource().chunkMap.resendBiomesForChunks(chunks));
    }

    /**
     * The 4x4 cells (z * 4 + x) with a changed column: the new biome id (0-255) of the first one, -1 for an unchanged cell; null when
     * nothing changed.
     */
    static int[] changedCells(byte[] before, byte[] after) {
        int[] cells = null;
        for (int i = 0; i < 256; i++) {
            if (before[i] == after[i]) continue;
            if (cells == null) {
                cells = new int[16];
                java.util.Arrays.fill(cells, -1);
            }
            int cell = (i >> 6) * 4 + ((i & 15) >> 2);
            if (cells[cell] < 0) cells[cell] = after[i] & 255;
        }
        return cells;
    }

    private static boolean write(ServerLevel level, LevelChunk chunk, int[] cells) {
        var registry = level.registryAccess().registryOrThrow(Registries.BIOME);
        List<Holder<net.minecraft.world.level.biome.Biome>> holders = new ArrayList<>(16);
        boolean any = false;
        for (int id : cells) {
            Biome legacy = id < 0 ? null : Biome.getBiomeForId(id);
            var holder = legacy == null ? null
                    : registry.getHolder(ResourceKey.create(Registries.BIOME, BiomeBridge1122.modernId(legacy))).orElse(null);
            holders.add(holder);
            any |= holder != null;
        }
        if (!any) return false;
        // 1.12 biomes were per column: the whole height of a changed cell takes the new one
        chunk.fillBiomesFromNoise((x, y, z, sampler) -> {
            var holder = holders.get((z & 3) * 4 + (x & 3));
            return holder != null ? holder : chunk.getNoiseBiome(x, y, z);
        }, level.getChunkSource().randomState().sampler());
        chunk.setUnsaved(true);
        return true;
    }
}
