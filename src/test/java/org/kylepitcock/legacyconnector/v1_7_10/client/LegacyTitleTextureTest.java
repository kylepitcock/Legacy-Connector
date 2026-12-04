package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class LegacyTitleTextureTest {
    @Test
    void onlyLegacyVanillaBindingsUseTheRebuiltTitle() {
        assertEquals("minecraft:textures/gui/title/legacy_minecraft.png",
                TextureLocations.modern("minecraft", "textures/gui/title/minecraft.png").toString());
        assertEquals("example:textures/gui/title/minecraft.png",
                TextureLocations.modern("example", "textures/gui/title/minecraft.png").toString());
    }

    @Test
    void classicTitleDrawsReassembleTheWholeModernLogoWithoutItsBottomPadding() {
        BufferedImage logo = new BufferedImage(1096, 256, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < logo.getHeight(); y++) {
            for (int x = 0; x < logo.getWidth(); x++) {
                logo.setRGB(x, y, y < 176 ? 0xFF000000 | x / 4 : 0xFFFF00FF);
            }
        }
        BufferedImage sheet = LegacyGuiTextures.titleSheet(logo);
        assertEquals(256, sheet.getWidth());
        assertEquals(256, sheet.getHeight());
        for (int y = 0; y < 44; y++) {
            for (int x = 0; x < 274; x++) {
                int pixel = sheet.getRGB(x < 155 ? x : x - 155, x < 155 ? y : y + 45);
                assertEquals(0xFF000000 | x, pixel, "logo pixel " + x + "," + y);
            }
        }
        assertEquals(0, sheet.getRGB(155, 45), "the unused end of the second legacy strip stays transparent");
        assertEquals(0, sheet.getRGB(0, 44), "the separator row stays transparent");
        assertEquals(0, sheet.getRGB(0, 89), "the rest of the atlas stays transparent");
    }

    @Test
    void legacySheetsIncludingHighResolutionOverridesKeepTheirPixels() {
        for (int size : new int[] {256, 1024}) {
            BufferedImage oldSheet = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            oldSheet.setRGB(17, 51, 0x7FAB1234);
            assertSame(oldSheet, LegacyGuiTextures.titleSheet(oldSheet));
        }
    }
}
