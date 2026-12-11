package org.kylepitcock.legacyconnector.v1_12_2.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** paulscode's ATTENUATION_LINEAR gain, which the emulated sound system applies itself (OpenAL attenuates mono sources only). */
class LegacySoundLinearGain1122Test {
    @Test
    void gainFallsLinearlyToZeroAtTheRange() {
        assertEquals(1.0F, LegacySoundSystem1122.linearGain(0.0D, 16.0F));
        assertEquals(0.75F, LegacySoundSystem1122.linearGain(4.0D, 16.0F), 1e-6F);
        assertEquals(0.5F, LegacySoundSystem1122.linearGain(8.0D, 16.0F), 1e-6F);
        assertEquals(0.0F, LegacySoundSystem1122.linearGain(16.0D, 16.0F));
        assertEquals(0.0F, LegacySoundSystem1122.linearGain(500.0D, 16.0F));
    }
}
