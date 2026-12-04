package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class VanillaBlockProperties1122Test {
    @BeforeAll
    static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void plainVanillaBlocksHaveTheirRealHardnessAndResistance() {
        Block cobble = Vanilla1122.block("COBBLESTONE");
        assertEquals(2.0F, hardness(cobble));
        assertEquals(Blocks.COBBLESTONE.getExplosionResistance(), cobble.getExplosionResistance(null));
        assertEquals(-1.0F, hardness(Vanilla1122.block("BEDROCK")));
        assertEquals(2.0F, hardness(Vanilla1122.block("OAK_STAIRS")));
    }

    @Test
    void modernStandInsAndOnDemandVanillaWrappersHaveTheirRealProperties() {
        assertEquals(Blocks.COPPER_BLOCK.defaultDestroyTime(), hardness(Vanilla1122.standInBlock(Blocks.COPPER_BLOCK)));
        Block torch = Vanilla1122.blockForModern(Blocks.TORCH);
        assertEquals(Blocks.TORCH.defaultBlockState().getLightEmission(), torch.getLightValue(torch.getDefaultState()));
    }

    @Test
    void typedVanillaWrappersKeepTheSameProperties() {
        Block stone = VanillaBlocks1122.block("STONE", new legacyconnector.v1_12_2.net.minecraft.block.BlockStone());
        assertEquals(1.5F, hardness(stone));
        assertEquals(Blocks.STONE.getExplosionResistance(), stone.getExplosionResistance(null));
    }

    private static float hardness(Block block) {
        return block.getDefaultState().getBlockHardness(null, new BlockPos(0, 0, 0));
    }
}
