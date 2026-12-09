package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class ChunkBiomes1122Test {
    @Test
    void changedColumnsMarkTheirCells() {
        byte[] before = new byte[256];
        byte[] after = before.clone();
        assertNull(ChunkBiomes1122.changedCells(before, after));
        after[5 << 4 | 9] = (byte) 200; // x 9, z 5: cell x 2, z 1
        int[] cells = ChunkBiomes1122.changedCells(before, after);
        for (int i = 0; i < 16; i++) assertEquals(i == 1 * 4 + 2 ? 200 : -1, cells[i]);
    }
}
