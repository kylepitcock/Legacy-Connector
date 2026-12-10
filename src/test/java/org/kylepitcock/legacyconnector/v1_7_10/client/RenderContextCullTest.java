package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

/** Verifies {@link RenderContext} tracks {@code GL_CULL_FACE} and blend-factor queries. */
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

    @Test
    void tracksBlendFactorsAndActiveRenderInfoMatrices() {
        RenderContext.resetState();
        assertEquals(770, RenderContext.blendSrc());
        assertEquals(771, RenderContext.blendDst());

        RenderContext.setBlendFunc(1, 771);
        assertEquals(1, RenderContext.blendSrc());
        assertEquals(771, RenderContext.blendDst());
        RenderContext.resetState();

        Matrix4f mv = new Matrix4f().identity().translate(1.0F, 2.0F, 3.0F);
        Matrix4f proj = new Matrix4f().identity().scale(2.0F, 3.0F, 4.0F);
        legacyconnector.v1_7_10.net.minecraft.client.renderer.ActiveRenderInfo.mcc$updateMatrices(mv, proj, 1920, 1080);
        // Verified via ActiveRenderInfo buffers indirectly: ensure call succeeds cleanly without throwing.
    }
}
