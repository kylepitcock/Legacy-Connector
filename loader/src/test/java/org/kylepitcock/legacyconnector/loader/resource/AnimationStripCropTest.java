package org.kylepitcock.legacyconnector.loader.resource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** An animation strip whose height is not a multiple of its width is cut to whole frames, as 1.12 read it (#339). */
class AnimationStripCropTest {
    private static byte[] png(int w, int h) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) img.setRGB(0, y, 0xFF000000 | y);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private static BufferedImage read(byte[] b) throws Exception {
        return ImageIO.read(new ByteArrayInputStream(b));
    }

    @Test
    void cropsStripToWholeFrames() throws Exception {
        Map<String, byte[]> out = new LinkedHashMap<>();
        out.put("assets/m/textures/blocks/tv.png", png(28, 3648));
        out.put("assets/m/textures/blocks/tv.png.mcmeta", "{\"animation\":{\"frametime\":2}}".getBytes(StandardCharsets.UTF_8));
        LegacyResourceConverter.cropAnimationStrips(out);
        BufferedImage img = read(out.get("assets/m/textures/blocks/tv.png"));
        assertEquals(28, img.getWidth());
        assertEquals(130 * 28, img.getHeight());
        assertEquals(0xFF000000 | 5, img.getRGB(0, 5));
    }

    @Test
    void leavesWholeStripsExplicitFramesAndStills() throws Exception {
        assertNull(LegacyResourceConverter.cropToSquareFrames(png(16, 64)));
        assertNull(LegacyResourceConverter.cropToSquareFrames(png(16, 16)));
        Map<String, byte[]> out = new LinkedHashMap<>();
        byte[] odd = png(16, 40);
        out.put("assets/m/textures/blocks/a.png", odd);
        out.put("assets/m/textures/blocks/a.png.mcmeta", "{\"animation\":{\"height\":20}}".getBytes(StandardCharsets.UTF_8));
        byte[] still = png(16, 40);
        out.put("assets/m/textures/gui/b.png", still);
        LegacyResourceConverter.cropAnimationStrips(out);
        assertArrayEquals(odd, out.get("assets/m/textures/blocks/a.png"));
        assertArrayEquals(still, out.get("assets/m/textures/gui/b.png"));
    }
}
