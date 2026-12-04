package org.kylepitcock.legacyconnector.compat.groovyscript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class GroovyScript1122CompatTest {
    @Test
    void remapsOnlyDuringHostedScriptCompilationAndOnlyKnownLegacyNames() {
        assertEquals("net.minecraft.util.Tuple", GroovyScript1122Compat.legacyTypeName("net.minecraft.util.Tuple"));
        assertEquals("legacyconnector.v1_12_2.net.minecraft.util.Tuple", GroovyScript1122Compat.existingLegacyTypeName("net.minecraft.util.Tuple", getClass().getClassLoader()));
        assertEquals("net.minecraft.world.level.block.Blocks", GroovyScript1122Compat.existingLegacyTypeName("net.minecraft.world.level.block.Blocks", getClass().getClassLoader()));
        assertEquals("java.lang.String", GroovyScript1122Compat.existingLegacyTypeName("java.lang.String", getClass().getClassLoader()));
        assertEquals(null, GroovyScript1122Compat.legacyTypeName(null));
    }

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
