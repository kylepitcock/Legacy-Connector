package org.kylepitcock.legacyconnector.v1_12_2.adapter;

import legacyconnector.v1_12_2.net.minecraft.block.Block;

/**
 * One of several modern blocks that hold the states of ONE 1.12.2 legacy block, because its subtypes need different block tags
 * (Thermal Foundation's ore block: copper, tin, ... each is its own block, so {@code c:ores/copper} names copper ore only). It behaves
 * exactly like the legacy block's base {@link Legacy1122Block} (same META property, same legacy block behind it); only the registry
 * name, and with it the tags and the blockstate file, differ. {@code SubtypeBlocks1122} decides which metadata lives in which block.
 */
public class SubtypeBlock1122 extends Legacy1122Block {
    public SubtypeBlock1122(Block legacy, Properties properties) {
        super(legacy, properties);
    }
}
