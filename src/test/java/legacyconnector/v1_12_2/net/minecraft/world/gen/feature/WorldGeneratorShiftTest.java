package legacyconnector.v1_12_2.net.minecraft.world.gen.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;

class WorldGeneratorShiftTest {
    private static class TrackingWorld extends World {
        net.minecraft.core.BlockPos read;

        TrackingWorld() { super((LevelAccessor) null); }

        @Override public BlockState mcc$state(net.minecraft.core.BlockPos pos) {
            read = pos;
            return null;
        }
    }

    private static class Feature extends WorldGenerator {
        @Override public boolean generate(World world, Random random, BlockPos pos) {
            mcc$modernAt(world, pos);
            return true;
        }
    }

    @Test void featureReadsUseTheSameShiftAsLegacyWorldAccess() {
        var world = new TrackingWorld();
        var feature = new Feature();
        var pos = new BlockPos(17, 40, -8);
        try {
            feature.generate(world, new Random(1), pos);
            assertEquals(new net.minecraft.core.BlockPos(17, 40, -8), world.read);
            World.mcc$enterShifted(-64);
            feature.generate(world, new Random(1), pos);
            assertEquals(new net.minecraft.core.BlockPos(17, -24, -8), world.read);
        } finally {
            World.mcc$leaveShifted();
        }
        feature.generate(world, new Random(1), pos);
        assertEquals(new net.minecraft.core.BlockPos(17, 40, -8), world.read);
    }
}
