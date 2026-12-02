package org.kylepitcock.legacyconnector.v1_7_10.dimension;

/**
 * The monitor of legacy world generation on the server. The old server generated terrain, biomes and population of every dimension on its one thread,
 * so mods keep state between calls in statics: biome layer array caches shared by all their chunk managers (LOTR's, a copy of the vanilla
 * {@code IntCache}), generator fields, shared random sources. Modern worldgen runs on many workers, and a monitor per chunk manager still let two
 * dimensions (or two managers of one dimension: the biome source's and the level's) into the same static cache, which stayed corrupt for the rest of
 * the session. Every call the layer makes into a mod's chunk manager or chunk provider on the server holds this one monitor.
 */
public final class LegacyGeneration {
    public static final Object LOCK = new Object();

    private LegacyGeneration() {}
}
