package org.kylepitcock.legacyconnector.compat.mods.railcraft;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RailcraftNeiTest {
    @Test
    void preservesRareNonZeroChance() {
        assertEquals("0.005%", RailcraftNei.formatChance(5.0E-5F));
        assertEquals("0.000005%", RailcraftNei.formatChance(5.0E-8F));
        assertEquals("1.4E-43%", RailcraftNei.formatChance(Float.MIN_VALUE));
    }

    @Test
    void keepsCommonChanceLabelsCompact() {
        assertEquals("0.5%", RailcraftNei.formatChance(0.005F));
        assertEquals("12%", RailcraftNei.formatChance(0.12F));
        assertEquals("50%", RailcraftNei.formatChance(0.5F));
    }
}
