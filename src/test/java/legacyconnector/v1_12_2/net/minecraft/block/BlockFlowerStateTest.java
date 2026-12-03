package legacyconnector.v1_12_2.net.minecraft.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.block.BlockFlower.EnumFlowerType;
import legacyconnector.v1_12_2.net.minecraft.init.Blocks;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.StatesBridge1122;

class BlockFlowerStateTest {
    @BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test void eachRedFlowerPropertyAndMetadataRoundTripsToItsModernBlock() {
        var block = Blocks.RED_FLOWER;
        var property = block.getTypeProperty();
        assertEquals("type", property.getName());
        assertSame(property, block.getBlockState().getProperty("type"));
        assertNull(block.getBlockState().getProperty("missing"));
        assertEquals(9, property.getAllowedValues().size());
        assertTrue(block.getDefaultState().getPropertyKeys().contains(property));
        var modern = List.of(net.minecraft.world.level.block.Blocks.POPPY, net.minecraft.world.level.block.Blocks.BLUE_ORCHID,
                net.minecraft.world.level.block.Blocks.ALLIUM, net.minecraft.world.level.block.Blocks.AZURE_BLUET,
                net.minecraft.world.level.block.Blocks.RED_TULIP, net.minecraft.world.level.block.Blocks.ORANGE_TULIP,
                net.minecraft.world.level.block.Blocks.WHITE_TULIP, net.minecraft.world.level.block.Blocks.PINK_TULIP,
                net.minecraft.world.level.block.Blocks.OXEYE_DAISY);
        for (int meta = 0; meta < modern.size(); meta++) {
            var state = block.getStateFromMeta(meta);
            assertEquals(meta, block.getMetaFromState(state));
            assertEquals(meta, state.getValue(property).getMeta());
            var parsed = property.parseValue(state.getValue(property).getName());
            assertTrue(parsed.isPresent());
            assertEquals(state, block.getDefaultState().withProperty(property, parsed.get()));
            assertSame(modern.get(meta), StatesBridge1122.toModern(state).getBlock());
            assertEquals(state, StatesBridge1122.toLegacy(modern.get(meta).defaultBlockState()));
        }
        assertEquals(EnumFlowerType.POPPY, block.getStateFromMeta(9).getValue(property));
    }

    @Test void yellowFlowerExposesOnlyDandelionType() {
        var block = Blocks.YELLOW_FLOWER;
        var property = block.getTypeProperty();
        assertEquals("type", property.getName());
        assertSame(property, block.getBlockState().getProperty("type"));
        assertFalse(property.parseValue("poppy").isPresent());
        assertEquals(List.of(EnumFlowerType.DANDELION), List.copyOf(property.getAllowedValues()));
        var state = block.getStateFromMeta(0);
        assertEquals(EnumFlowerType.DANDELION, state.getValue(property));
        assertEquals(0, block.getMetaFromState(state));
        assertSame(net.minecraft.world.level.block.Blocks.DANDELION, StatesBridge1122.toModern(state).getBlock());
    }
}
