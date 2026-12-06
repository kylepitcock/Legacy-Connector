package legacyconnector.v1_12_2.net.minecraft.entity;

import java.util.HashSet;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EntityOpaqueRegion1122Test {
    @Test void samplesEyeCornersAndStopsAtSuffocatingBlock() {
        Set<BlockPos> sampled = new HashSet<>();
        assertFalse(Entity.mcc$sampleOpaque(false, 0, 10, 0, 2, 1, p -> { sampled.add(p); return false; }));
        assertEquals(8, sampled.size());
        assertTrue(sampled.contains(new BlockPos(-1, 10, -1)));
        assertTrue(sampled.contains(new BlockPos(0, 11, 0)));
        assertTrue(Entity.mcc$sampleOpaque(false, 0, 10, 0, 2, 1,
                p -> p.equals(new BlockPos(-1, 10, -1))));
    }

    @Test void noClipNeverReadsBlocks() {
        assertFalse(Entity.mcc$sampleOpaque(true, 0, 0, 0, 1, 1,
                p -> { throw new AssertionError("noClip queried a block"); }));
    }
}
