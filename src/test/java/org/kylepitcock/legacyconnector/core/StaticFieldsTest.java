package org.kylepitcock.legacyconnector.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StaticFieldsTest {
    static final class Holder {
        public static final Object VALUE = null;
        static boolean initialized;
        static {
            initialized = true;
        }
    }

    /** Capability and ObjectHolder injection write mods' static final fields; no Unsafe method removed after Java 21 may be involved. */
    @Test
    void writesAStaticFinalFieldOfAnUninitializedClass() throws Exception {
        StaticFields.set(Holder.class.getDeclaredField("VALUE"), "filled");
        assertEquals("filled", Holder.class.getDeclaredField("VALUE").get(null));
    }
}
