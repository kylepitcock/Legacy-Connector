package legacyconnector.v1_12_2.net.minecraftforge.registries;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.material.Material;
import legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyInteger;
import legacyconnector.v1_12_2.net.minecraft.block.state.BlockStateContainer;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Registries1122;

class BlockStateMapIteration1122Test {
    @org.junit.jupiter.api.BeforeAll
    static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private static final PropertyInteger META = PropertyInteger.create("metadata", 0, 3);

    private static class FourStateBlock extends Block {
        FourStateBlock() { super(Material.ROCK); }
        @Override public BlockStateContainer createBlockState() { return new BlockStateContainer(this, META); }
        @Override public int getMetaFromState(IBlockState state) { return state.getValue(META); }
        @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(META, meta & 3); }
    }

    @Test
    void snapshotsRegisteredStatesAndTheirCanonicalMetadata() {
        var block = new FourStateBlock();
        var name = new ResourceLocation("test", "state_map_iteration");
        block.setRegistryName(name);
        Registries1122.BLOCKS.registerVanilla(block);
        try {
            var gameData = GameData.getBlockStateIDMap();
            List<IBlockState> all = new ArrayList<>();
            gameData.forEach(all::add);
            List<IBlockState> ours = all.stream().filter(s -> s.getBlock() == block).toList();
            assertEquals(4, ours.size());
            for (int meta = 0; meta < 4; meta++) {
                IBlockState state = block.getStateFromMeta(meta);
                assertTrue(ours.contains(state));
                assertSame(state, gameData.getByValue(gameData.get(state)));
            }
            assertEquals(all.size(), gameData.size());
            assertEquals(all, java.util.stream.StreamSupport.stream(Block.BLOCK_STATE_IDS.spliterator(), false).toList());
            var snapshot = gameData.iterator();
            Registries1122.BLOCKS.remove(name);
            List<IBlockState> oldSnapshot = new ArrayList<>();
            snapshot.forEachRemaining(oldSnapshot::add);
            assertTrue(oldSnapshot.stream().anyMatch(s -> s.getBlock() == block));
            assertFalse(java.util.stream.StreamSupport.stream(gameData.spliterator(), false).anyMatch(s -> s.getBlock() == block));
        } finally {
            Registries1122.BLOCKS.remove(name);
        }
    }
}
