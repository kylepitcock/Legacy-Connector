package org.kylepitcock.legacyconnector.compat.thaumcraft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Set;
import org.junit.jupiter.api.Test;

class Tc4ResearchKeysTest {
    private static final Set<String> REGISTERED = Set.of("thaumaturge:alchemical_manufacture", "thaumaturge:infusion", "other:infusion",
            "thaumaturge:foo_bar", "thaumaturge:foob_ar");

    @Test
    void upperCaseKeysFoldOntoTheNativeId() {
        assertEquals("thaumaturge:alchemical_manufacture", Tc4ResearchKeys.resolve(REGISTERED, "ALCHEMICALMANUFACTURE"));
        assertEquals("thaumaturge:infusion", Tc4ResearchKeys.resolve(REGISTERED, "INFUSION"));
    }

    @Test
    void explicitNamespacesAreHonoredAndAmbiguityResolvesToNothing() {
        assertEquals("other:infusion", Tc4ResearchKeys.resolve(REGISTERED, "other:infusion"));
        assertNull(Tc4ResearchKeys.resolve(REGISTERED, "other:missing"));
        assertNull(Tc4ResearchKeys.resolve(REGISTERED, "FOOBAR"));
        assertEquals("thaumaturge:foo_bar", Tc4ResearchKeys.resolve(REGISTERED, "thaumaturge:foo_bar"));
        assertNull(Tc4ResearchKeys.resolve(REGISTERED, "UNKNOWN"));
        assertNull(Tc4ResearchKeys.resolve(REGISTERED, " "));
        assertNull(Tc4ResearchKeys.resolve(REGISTERED, null));
    }
}
