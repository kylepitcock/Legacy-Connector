package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class OreHostTest {
    @Test
    void stoneOres() {
        assertNull(OreHost.of(List.of("oreCopper", "Copper Ore"), "pickaxe"));
        assertNull(OreHost.of(List.of("oreClathrateRedstone", "Destabilized Redstone Ore"), "pickaxe"));
        assertNull(OreHost.of(List.of("oreEnderium", "Enderium Ore"), null));
    }

    @Test
    void otherGrounds() {
        assertEquals("sand", OreHost.of(List.of("oreClathrateOilSand", "Oil Sand"), "shovel"));
        assertEquals("gravel", OreHost.of(List.of("oreClathrateOilShale", "Oil Shale"), "shovel"));
        assertEquals("netherrack", OreHost.of(List.of("oreClathrateGlowstone", "Energized Netherrack"), "pickaxe"));
        assertEquals("end_stone", OreHost.of(List.of("oreClathrateEnder", "Resonant End Stone"), "pickaxe"));
        assertEquals("", OreHost.of(List.of("oreSomething", "Something"), "shovel"));
    }
}
