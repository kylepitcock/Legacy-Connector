package org.kylepitcock.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class ResourceCompatNamesTest {
    @Test
    void assetNamesAreTheTranslatedJars() {
        assertEquals("assets/ic2/sounds/machines/electro_furnace/electrofurnaceloop.ogg",
                ResourceCompat.lowerAssets("assets/ic2/sounds/Machines/Electro Furnace/ElectroFurnaceLoop.ogg"));
        assertEquals("/assets/mod/a_b.txt", ResourceCompat.lowerAssets("/assets/mod/A B.txt"));
        assertNull(ResourceCompat.lowerAssets("assets/mod/plain_name.txt"));
        assertNull(ResourceCompat.lowerAssets("com/example/Some File.txt"));
    }
}
