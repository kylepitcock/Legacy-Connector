package legacyconnector.v1_7_10.net.minecraft.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Verifies {@link MouseHelper#mcc$updateDelta} LWJGL2 delta convention, sub-pixel remainder preservation, and cursor reset. */
class MouseHelperTest {
    @Test
    void updatesDeltasWithSubPixelRemaindersAndResets() {
        MouseHelper helper = new MouseHelper();

        helper.mcc$updateDelta(100.0D, 200.0D);
        assertEquals(0, helper.deltaX);
        assertEquals(0, helper.deltaY);

        helper.mcc$updateDelta(110.4D, 194.4D);
        assertEquals(10, helper.deltaX);
        assertEquals(5, helper.deltaY);

        helper.mcc$updateDelta(111.1D, 193.8D);
        assertEquals(1, helper.deltaX);
        assertEquals(1, helper.deltaY);

        helper.mcc$resetCursor();
        assertEquals(0, helper.deltaX);
        assertEquals(0, helper.deltaY);

        helper.mcc$updateDelta(500.0D, 300.0D);
        assertEquals(0, helper.deltaX);
        assertEquals(0, helper.deltaY);
    }

    @Test
    void tracksConsumedFrameAndClearsOnNextFrameOrReset() {
        MouseHelper helper = new MouseHelper();
        helper.mcc$resetCursor();
        assertFalse(MouseHelper.mcc$isConsumed(10L));

        MouseHelper.mcc$markConsumed(10L);
        assertTrue(MouseHelper.mcc$isConsumed(10L));
        assertFalse(MouseHelper.mcc$isConsumed(11L));

        helper.mcc$resetCursor();
        assertFalse(MouseHelper.mcc$isConsumed(10L));
    }
}
