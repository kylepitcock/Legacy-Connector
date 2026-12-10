package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Verifies {@link RenderContext} tracks {@code GL_CULL_FACE} state across toggles and resets. */
class RenderContextCullTest {
    @Test
    void tracksCullStateAndResetsToFalse() {
        RenderContext.resetState();
        assertFalse(RenderContext.cull());

        RenderContext.setCull(true);
        assertTrue(RenderContext.cull());

        RenderContext.pushAttrib(0x2000 /* GL_ENABLE_BIT */);
        RenderContext.setCull(false);
        assertFalse(RenderContext.cull());

        // Headless test: RenderContext.popAttrib() calls GL11.glDisable/glEnable which no-ops off render thread,
        // so verify resetState() always restores default false cleanly.
        RenderContext.resetState();
        assertFalse(RenderContext.cull());
    }
}
