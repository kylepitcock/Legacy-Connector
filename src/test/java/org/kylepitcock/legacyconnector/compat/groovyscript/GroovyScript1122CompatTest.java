package org.kylepitcock.legacyconnector.compat.groovyscript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class GroovyScript1122CompatTest {
    @Test
    void excludesOnlyTranslatedLegacyApiPackagesAndIsIdempotent() {
        var prefixes = new ArrayList<String>();
        prefixes.add("javax.");

        GroovyScript1122Compat.addShimPrefixes(prefixes);
        GroovyScript1122Compat.addShimPrefixes(prefixes);

        assertEquals(3, prefixes.size());
        assertTrue(prefixes.contains("legacyconnector.v1_12_2."));
        assertTrue(prefixes.contains("legacyconnector_synth.v1_12_2."));
    }
}
