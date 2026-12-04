package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class CoremodBooleanCombineTest {
    @Test void bitwiseHookOperationsPreserveTheOriginalValue() {
        for (boolean old : new boolean[]{false, true}) for (boolean hook : new boolean[]{false, true}) {
            assertEquals(old & hook, CoremodSites.booleanOperation("iand", old, hook));
            assertEquals(old | hook, CoremodSites.booleanOperation("ior", old, hook));
            assertEquals(old ^ hook, CoremodSites.booleanOperation("ixor", old, hook));
            assertEquals(hook, CoremodSites.booleanOperation("", old, hook));
        }
    }

    @Test void integerBitOperationsAreNotArithmeticSubtraction() {
        assertEquals(2, CoremodSites.arithmetic("iand", 6, 3));
        assertEquals(7, CoremodSites.arithmetic("ior", 6, 3));
        assertEquals(5, CoremodSites.arithmetic("ixor", 6, 3));
    }
}
