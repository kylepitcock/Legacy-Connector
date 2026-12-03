package legacyconnector.v1_7_10.net.minecraft.world.gen.feature;

import java.util.Random;
import legacyconnector.v1_7_10.net.minecraft.block.BlockSapling;
import legacyconnector.v1_7_10.net.minecraft.init.Blocks;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge;

/** Places a vanilla configured feature for a legacy vanilla generator (trees, grass patches). */
final class ModernFeature {
    private ModernFeature() {}

    /**
     * A legacy vanilla tree generator: 1.7.10 and older grew a tree only on soil (grass, dirt, farmland, or a block that holds saplings).
     * The modern tree feature has no such test (a placed feature's predicate does that) and puts dirt under its trunk wherever it starts,
     * so mod biome decorators, which hand it the topmost block, planted oaks on the canopies of other trees.
     */
    static boolean tree(World world, String id, Random random, int x, int y, int z) {
        return onSoil(world, x, y, z) && place(world, id, random, x, y, z);
    }

    private static boolean onSoil(World world, int x, int y, int z) {
        var below = world.getBlock(x, y - 1, z);
        if (below == null || below == Blocks.air) return false;
        if (below == Blocks.grass || below == Blocks.dirt || below == Blocks.farmland) return true;
        var state = BlockBridge.toModern(below, world.getBlockMetadata(x, y - 1, z));
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) return false;
        return state.is(BlockTags.DIRT) || state.is(net.minecraft.world.level.block.Blocks.FARMLAND)
                || below.canSustainPlant(world, x, y - 1, z, ForgeDirection.UP, (BlockSapling) Blocks.sapling);
    }

    static boolean place(World world, String id, Random random, int x, int y, int z) {
        if (!(world.mcc$level() instanceof WorldGenLevel level)) return false;
        var server = level.getLevel();
        var feature = server.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(ResourceLocation.withDefaultNamespace(id));
        if (feature == null) return false;
        return feature.place(level, server.getChunkSource().getGenerator(), RandomSource.create(random.nextLong()), new BlockPos(x, y, z));
    }
}
