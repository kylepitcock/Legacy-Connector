package legacyconnector.v1_7_10.net.minecraft.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Verifies {@link World#mcc$skyLightAt} returns full sky light above {@code maxBuildHeight} when sky light exists. */
class WorldSkyLightTest {
    @Test
    void returnsFullSkyLightAboveBuildHeightWhenDimensionHasSkyLight() {
        assertEquals(15, World.mcc$skyLightAt(3064, 320, true, 0));
        assertEquals(15, World.mcc$skyLightAt(320, 320, true, 0));
        assertEquals(0, World.mcc$skyLightAt(3064, 320, false, 0));
        assertEquals(7, World.mcc$skyLightAt(100, 320, true, 7));
    }
}
