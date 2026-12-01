package org.kylepitcock.legacyconnector.loader.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** JPEG (and other ImageIO formats) textures legacy mods bind are re-encoded as PNG under the same name: NativeImage reads only PNG (#339). */
class NonPngImageTest {
    private static byte[] encode(String format, int w, int h) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setRGB(x, y, 0x804020);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(img, format, out));
        return out.toByteArray();
    }

    private static boolean isPng(byte[] b) {
        return b.length > 4 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
    }

    @Test
    void jpegTextureBecomesPngUnderItsName() throws Exception {
        LegacyResourceConverter conv = new LegacyResourceConverter();
        conv.accept("assets/avp/models/m577apc/apc02.jpg", encode("jpg", 8, 4));
        byte[] out = conv.finish().get("assets/avp/models/m577apc/apc02.jpg");
        assertNotNull(out);
        assertTrue(isPng(out));
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(out));
        assertEquals(8, img.getWidth());
        assertEquals(4, img.getHeight());
    }

    @Test
    void pngNamedFileWithJpegContentIsReencoded() throws Exception {
        assertTrue(isPng(LegacyResourceConverter.toPng(encode("jpg", 4, 4))));
    }

    @Test
    void pngAndUnreadableDataStayAsTheyAre() throws Exception {
        assertNull(LegacyResourceConverter.toPng(encode("png", 4, 4)));
        assertNull(LegacyResourceConverter.toPng(new byte[] {1, 2, 3, 4, 5}));
    }
}
