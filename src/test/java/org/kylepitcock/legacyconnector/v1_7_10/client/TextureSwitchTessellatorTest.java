package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.*;

import legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureManager;
import org.junit.jupiter.api.Test;

class TextureSwitchTessellatorTest {
    @Test
    void textureSwitchKeepsColorLightNormalAndTranslation() {
        RenderContext.Capture capture = RenderContext.beginCapture();
        Tessellator tessellator = Tessellator.mcc$get$instance();
        try {
            tessellator.startDrawingQuads();
            tessellator.setColorOpaque(0, 200, 200);
            tessellator.setBrightness(200);
            tessellator.setNormal(0, 0, 1);
            tessellator.setTranslation(2, 3, 4);
            quad(tessellator);
            TextureManager.INSTANCE.bindTexture("/first.png");
            assertTrue(tessellator.isDrawing);
            quad(tessellator);
            TextureManager.INSTANCE.bindTexture("/second.png");
            quad(tessellator);
            tessellator.draw();

            assertEquals(3, capture.size());
            for (int q = 0; q < capture.size(); q++) {
                assertEquals(0xFF00C8C8L, (long) capture.get(q, 0, 5));
                assertTrue(capture.ownColor(q, 0));
                assertEquals(200, capture.get(q, 0, 6));
                assertEquals(1, capture.get(q, 0, 8));
                assertEquals(2, capture.get(q, 0, 0));
                assertEquals(3, capture.get(q, 0, 1));
                assertEquals(4, capture.get(q, 0, 2));
                assertNotEquals(0, (int) capture.get(q, 0, 9));
            }
            assertEquals("/first.png", capture.sheet(1));
            assertEquals("/second.png", capture.sheet(2));
            assertNotEquals(capture.texture(1), capture.texture(2));
        } finally {
            tessellator.mcc$reset();
            tessellator.setTranslation(0, 0, 0);
            RenderContext.endCapture();
        }
    }

    @Test
    void textureSwitchKeepsPrimitiveModeAndDisabledColor() {
        RenderContext.Capture capture = RenderContext.beginCapture();
        Tessellator tessellator = Tessellator.mcc$get$instance();
        try {
            tessellator.startDrawing(LegacyVertices.GL_TRIANGLES);
            tessellator.setColorOpaque(20, 40, 60);
            tessellator.disableColor();
            TextureManager.INSTANCE.bindTexture("/triangles.png");
            tessellator.setColorOpaque(255, 0, 0);
            tessellator.addVertex(0, 0, 0);
            tessellator.addVertex(1, 0, 0);
            tessellator.addVertex(0, 1, 0);
            tessellator.draw();

            assertEquals(1, capture.size());
            assertEquals(0xFF14283CL, (long) capture.get(0, 0, 5));
        } finally {
            tessellator.mcc$reset();
            RenderContext.endCapture();
        }
    }

    private static void quad(Tessellator tessellator) {
        tessellator.addVertexWithUV(0, 0, 0, 0, 0);
        tessellator.addVertexWithUV(1, 0, 0, 1, 0);
        tessellator.addVertexWithUV(1, 1, 0, 1, 1);
        tessellator.addVertexWithUV(0, 1, 0, 0, 1);
    }
}
