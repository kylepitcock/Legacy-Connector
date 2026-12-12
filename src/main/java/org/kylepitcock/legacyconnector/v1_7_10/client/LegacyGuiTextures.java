package org.kylepitcock.legacyconnector.v1_7_10.client;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.function.Supplier;
import javax.imageio.ImageIO;

/**
 * Vanilla 1.7.10 GUI sheets that no longer exist, rebuilt from their modern sprites at the legacy layout so legacy screens
 * that bind them draw real art instead of the missing texture: {@code textures/gui/achievement/achievement_background.png}
 * (Thaumcraft's "Research Completed" popup draws its toast from it), and {@code textures/gui/book.png} with its page arrows
 * (served as {@code textures/gui/legacy_book.png}; modern vanilla moved the arrows to sprites, and Witchery's books draw their
 * page-turn buttons from the sheet). The title logo is also split back into its two classic strips under a separate location, so the
 * modern title screen keeps its horizontal logo.
 */
public final class LegacyGuiTextures {
    private LegacyGuiTextures() {
    }

    public static void contribute(Map<String, Supplier<byte[]>> out) {
        try {
            byte[] source = LegacySprites.modTexture("minecraft", "textures/gui/title/minecraft.png");
            if (source != null) {
                BufferedImage logo = ImageIO.read(new ByteArrayInputStream(source));
                if (logo != null) {
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    ImageIO.write(titleSheet(logo), "png", bytes);
                    byte[] png = bytes.toByteArray();
                    out.put("assets/minecraft/" + TITLE, () -> png);
                }
            }
        } catch (IOException | RuntimeException e) {
            // a missing title texture keeps the missing texture
        }
        containerSheets(out);
        try {
            BufferedImage sheet = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = sheet.createGraphics();
            // the achievement frames (normal and special) at (0, 202) and (26, 202), the toast at (96, 202)
            draw(g, "textures/gui/sprites/advancements/task_frame_obtained.png", 0, 202);
            draw(g, "textures/gui/sprites/advancements/challenge_frame_obtained.png", 26, 202);
            draw(g, "textures/gui/sprites/toast/advancement.png", 96, 202);
            g.dispose();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(sheet, "png", bytes);
            byte[] png = bytes.toByteArray();
            out.put("assets/minecraft/textures/gui/achievement/achievement_background.png", () -> png);
        } catch (IOException | RuntimeException e) {
            // legacy screens keep the missing texture
        }
        try {
            BufferedImage sheet = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = sheet.createGraphics();
            draw(g, "textures/gui/book.png", 0, 0);
            // 1.7.10's GuiScreenBook buttons: forward at (0, 192), backward at (0, 205), highlighted 23 px to the right
            draw(g, "textures/gui/sprites/widget/page_forward.png", 0, 192);
            draw(g, "textures/gui/sprites/widget/page_forward_highlighted.png", 23, 192);
            draw(g, "textures/gui/sprites/widget/page_backward.png", 0, 205);
            draw(g, "textures/gui/sprites/widget/page_backward_highlighted.png", 23, 205);
            g.dispose();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(sheet, "png", bytes);
            byte[] png = bytes.toByteArray();
            out.put("assets/minecraft/" + BOOK, () -> png);
        } catch (IOException | RuntimeException e) {
            // legacy books keep the modern sheet, without arrows
        }
    }

    /**
     * Container sheets that vanilla 1.20.2 cut the animated parts out of (they became GUI sprites), put back at their 1.7.10 positions
     * so legacy machines that bind the vanilla sheet by path and blit the flame, arrow or bubbles from it (IC2 Classic's Iron Furnace
     * draws its burn and progress meters from {@code textures/gui/container/furnace.png}) show them. The background region is untouched.
     */
    static void containerSheets(Map<String, Supplier<byte[]>> out) {
        compose(out, FURNACE, "textures/gui/container/furnace.png",
                "textures/gui/sprites/container/furnace/lit_progress.png", 176, 0,
                "textures/gui/sprites/container/furnace/burn_progress.png", 176, 14);
        compose(out, BREWING, "textures/gui/container/brewing_stand.png",
                "textures/gui/sprites/container/brewing_stand/brew_progress.png", 176, 0,
                "textures/gui/sprites/container/brewing_stand/bubbles.png", 185, 0);
    }

    private static void compose(Map<String, Supplier<byte[]>> out, String target, String base, Object... sprites) {
        try {
            BufferedImage sheet = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = sheet.createGraphics();
            draw(g, base, 0, 0);
            for (int i = 0; i < sprites.length; i += 3) draw(g, (String) sprites[i], (Integer) sprites[i + 1], (Integer) sprites[i + 2]);
            g.dispose();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(sheet, "png", bytes);
            byte[] png = bytes.toByteArray();
            out.put("assets/minecraft/" + target, () -> png);
        } catch (IOException | RuntimeException e) {
            // the machine keeps the modern sheet, without the animated parts
        }
    }

    static final String FURNACE = "textures/gui/legacy_furnace.png";
    static final String BREWING = "textures/gui/legacy_brewing_stand.png";

    /** The rebuilt 1.7.10 book sheet ({@link TextureLocations} sends {@code textures/gui/book.png} here). */
    static final String BOOK = "textures/gui/legacy_book.png";

    /** A separate location because modern screens still use the horizontal title texture. */
    static final String TITLE = "textures/gui/title/legacy_minecraft.png";

    /** The classic title has two strips at (0, 0) and (0, 45); the modern logo is one horizontal strip. */
    static BufferedImage titleSheet(BufferedImage logo) {
        // A mod or pack may already supply the old square sheet, including a high-resolution copy.
        if (logo.getWidth() == logo.getHeight()) return logo;
        BufferedImage strip = new BufferedImage(274, 44, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = strip.createGraphics();
        // LogoRenderer draws the top 44 rows of the modern 256x64 layout, also shipped at 4x resolution.
        g.drawImage(logo, 0, 0, 274, 44, 0, 0, logo.getWidth(), logo.getHeight() * 44 / 64, null);
        g.dispose();
        BufferedImage sheet = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        g = sheet.createGraphics();
        g.drawImage(strip, 0, 0, 155, 44, 0, 0, 155, 44, null);
        g.drawImage(strip, 0, 45, 119, 89, 155, 0, 274, 44, null);
        g.dispose();
        return sheet;
    }

    private static void draw(Graphics2D g, String path, int x, int y) throws IOException {
        byte[] png = LegacySprites.vanillaTexture(path);
        if (png == null) return;
        g.drawImage(ImageIO.read(new ByteArrayInputStream(png)), x, y, null);
    }
}
