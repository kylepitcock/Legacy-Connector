package legacyconnector.v1_7_10.net.minecraft.client.gui;

import legacyconnector.v1_7_10.net.minecraft.util.IIcon;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext;

/** 1.7.10 drawing helpers, drawn through the active {@code GuiGraphics}. */
public class Gui {
    public static final ResourceLocation optionsBackground = new ResourceLocation("textures/gui/options_background.png");
    public static final ResourceLocation statIcons = new ResourceLocation("textures/gui/container/stats_icons.png");
    public static final ResourceLocation icons = new ResourceLocation("textures/gui/icons.png");
    protected float zLevel;

    protected void drawHorizontalLine(int x1, int x2, int y, int color) {
        if (x2 < x1) {
            int t = x1;
            x1 = x2;
            x2 = t;
        }
        drawRect(x1, y, x2 + 1, y + 1, color);
    }

    protected void drawVerticalLine(int x, int y1, int y2, int color) {
        if (y2 < y1) {
            int t = y1;
            y1 = y2;
            y2 = t;
        }
        drawRect(x, y1 + 1, x + 1, y2, color);
    }

    public static void drawRect(int x1, int y1, int x2, int y2, int color) {
        var gui = RenderContext.gui();
        if (gui != null) mcc$unmodulated(gui, () -> RenderContext.mcc$fill(gui, x1, y1, x2, y2, color));
        else if (RenderContext.pose() != null) mcc$flatQuad(x1, y1, x2, y2, color);
    }

    /** drawRect outside a screen (an item renderer drawing its own charge bar): 1.7.10's untextured quad on the current matrix. */
    private static void mcc$flatQuad(int x1, int y1, int x2, int y2, int color) {
        var t = legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator.mcc$get$instance();
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glDisable(legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glColor4f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F,
                (color >>> 24) / 255F);
        t.startDrawingQuads();
        t.addVertex(Math.min(x1, x2), Math.max(y1, y2), 0.0D);
        t.addVertex(Math.max(x1, x2), Math.max(y1, y2), 0.0D);
        t.addVertex(Math.max(x1, x2), Math.min(y1, y2), 0.0D);
        t.addVertex(Math.min(x1, x2), Math.min(y1, y2), 0.0D);
        t.draw();
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glEnable(legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glColor4f(1F, 1F, 1F, 1F);
    }

    /**
     * A textured quad on the bound texture at zLevel, as 1.7.10 drew every GUI primitive: item renderers (and tile entity renderers)
     * call the Gui helpers where there is no modern screen to blit to (IC2's texture copier draws its slot icon this way, #324).
     */
    private void mcc$quad(double x, double y, double width, double height, double minU, double minV, double maxU, double maxV) {
        var t = legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator.mcc$get$instance();
        t.startDrawingQuads();
        t.addVertexWithUV(x, y + height, zLevel, minU, maxV);
        t.addVertexWithUV(x + width, y + height, zLevel, maxU, maxV);
        t.addVertexWithUV(x + width, y, zLevel, maxU, minV);
        t.addVertexWithUV(x, y, zLevel, minU, minV);
        t.draw();
    }

    /**
     * 1.7.10's drawRect/drawGradientRect set their own GL colour, so a glColor4f left behind by earlier drawing never touched them.
     * The modern fill is modulated by the shader colour at flush time: Mystcraft's pulsing panel (glColor4f(.5,.5,.5,alpha)) turned the
     * black name field of the book binder translucent. The fill is drawn with a white modulator and flushed before the colour returns.
     */
    static void mcc$unmodulated(net.minecraft.client.gui.GuiGraphics gui, Runnable draw) {
        float[] c = com.mojang.blaze3d.systems.RenderSystem.getShaderColor();
        if (c[0] == 1f && c[1] == 1f && c[2] == 1f && c[3] == 1f) {
            draw.run();
            return;
        }
        float r = c[0], g = c[1], b = c[2], a = c[3];
        gui.flush();
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        try {
            draw.run();
            gui.flush();
        } finally {
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(r, g, b, a);
        }
    }

    protected void drawGradientRect(int x1, int y1, int x2, int y2, int colorTop, int colorBottom) {
        var gui = RenderContext.gui();
        if (gui == null) return;
        // 1.7.10 drew the gradient at zLevel (tooltips raise it to 300 to lie over items); a lowered one stays at z 0 as it always did here
        int z = Math.max(0, (int) zLevel);
        var type = RenderContext.mcc$guiDepthOff() ? net.minecraft.client.renderer.RenderType.guiOverlay() : net.minecraft.client.renderer.RenderType.gui();
        mcc$unmodulated(gui, () -> gui.fillGradient(type, x1, y1, x2, y2, colorTop, colorBottom, z));
    }

    public void drawCenteredString(FontRenderer font, String text, int x, int y, int color) {
        font.drawStringWithShadow(text, x - font.getStringWidth(text) / 2, y, color);
    }

    public void drawString(FontRenderer font, String text, int x, int y, int color) {
        font.drawStringWithShadow(text, x, y, color);
    }

    /** Blits a 256x256-texture region from the bound texture (the classic 1.7.10 behaviour). */
    public void drawTexturedModalRect(int x, int y, int u, int v, int width, int height) {
        var gui = RenderContext.gui();
        if (gui == null) {
            if (RenderContext.pose() != null) mcc$quad(x, y, width, height, u / 256.0D, v / 256.0D, (u + width) / 256.0D, (v + height) / 256.0D);
            return;
        }
        // blit draws at once while legacy Tessellator geometry waits in the batch: flush it first so the order stays 1.7.10's
        // (Thaumcraft's darkening overlay, batched, covered the Thaumonomicon frame blitted after it)
        RenderContext.mcc$flushGui(gui);
        if (!RenderContext.texture2dEnabled()) {
            // glDisable(GL_TEXTURE_2D) makes the quad a flat rectangle in the current colour (Fisk's Heroes' key list draws its
            // translucent black background this way; it came out as a piece of the bound texture, narrower than its text)
            RenderContext.mcc$fill(gui, x, y, x + width, y + height, RenderContext.argb());
            return;
        }
        org.kylepitcock.legacyconnector.v1_7_10.client.SidePanels.drawn(gui.pose(), x, y, width, height);
        if (mcc$blitVanillaSheet(gui, x, y, u, v, width, height)) return;
        gui.blit(RenderContext.texture(), x, y, u, v, width, height);
    }

    /**
     * Forge 1.4.7: a screen binds {@code /terrain.png} or {@code /gui/items.png} and draws a tile of it by pixel position (a tank gauge
     * tiles the liquid's block texture, {@code index % 16 * 16, index / 16 * 16}; Thermal Expansion, BuildCraft, Forestry). Those sheets do
     * not exist any more: each 16x16 cell is the sprite the sheet tables name ({@code SpriteSheets147}), so the rectangle is drawn cell by
     * cell from the block atlas, partial cells included. False when another texture is bound.
     */
    private static boolean mcc$blitVanillaSheet(net.minecraft.client.gui.GuiGraphics gui, int x, int y, int u, int v, int width, int height) {
        String sheet = RenderContext.sheet();
        if (sheet == null) return false;
        String norm = org.kylepitcock.legacyconnector.v1_6_4.bridge.SpriteSheets147.normalize(sheet);
        boolean terrain = norm.equals(org.kylepitcock.legacyconnector.v1_6_4.bridge.SpriteSheets147.TERRAIN);
        if (!terrain && !norm.equals(org.kylepitcock.legacyconnector.v1_6_4.bridge.SpriteSheets147.ITEMS)) return false;
        if (u < 0 || v < 0 || width <= 0 || height <= 0) return true;
        var atlas = net.minecraft.client.Minecraft.getInstance().getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS);
        for (int py = v; py < v + height; ) {
            int cellV = py >> 4, offV = py & 15, h = Math.min(16 - offV, v + height - py);
            for (int px = u; px < u + width; ) {
                int cellU = px >> 4, offU = px & 15, w = Math.min(16 - offU, u + width - px);
                int index = cellV * 16 + cellU;
                if (index < 256) {
                    IIcon icon = org.kylepitcock.legacyconnector.v1_6_4.bridge.SpriteSheets147.icon(sheet, index, terrain);
                    if (icon != null) {
                        var sprite = atlas.apply(net.minecraft.resources.ResourceLocation.parse(icon.mcc$modernName()));
                        int sw = sprite.contents().width(), sh = sprite.contents().height();
                        float du = sprite.getU1() - sprite.getU0(), dv = sprite.getV1() - sprite.getV0();
                        if (du > 0 && dv > 0) {
                            int atlasW = Math.round(sw / du), atlasH = Math.round(sh / dv);
                            gui.blit(sprite.atlasLocation(), x + px - u, y + py - v, w, h,
                                    sprite.getU0() * atlasW + offU * sw / 16.0F, sprite.getV0() * atlasH + offV * sh / 16.0F,
                                    Math.max(1, w * sw / 16), Math.max(1, h * sh / 16), atlasW, atlasH);
                        }
                    }
                }
                px += w;
            }
            py += h;
        }
        return true;
    }

    public void drawTexturedModelRectFromIcon(int x, int y, IIcon icon, int width, int height) {
        var gui = RenderContext.gui();
        if (icon == null || (gui == null && RenderContext.pose() == null)) return;
        if (gui == null || !(icon instanceof legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureAtlasSprite)
                && !icon.getClass().getName().startsWith("legacyconnector.")) {
            // a mod's own IIcon is a UV rectangle on the texture the mod bound (OpenMods' FakeIcons on the guide book
            // sheet; the left page mirrored, minU > maxU): drawn as 1.7.10 did, a quad on the bound texture
            mcc$quad(x, y, width, height, icon.getMinU(), icon.getMinV(), icon.getMaxU(), icon.getMaxV());
            return;
        }
        RenderContext.mcc$flushGui(gui);
        var sprite =net.minecraft.client.Minecraft.getInstance().getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS)
                .apply(net.minecraft.resources.ResourceLocation.parse(icon.mcc$modernName()));
        gui.blit(x, y, 0, width, height, sprite);
    }

    public static void drawModalRectWithCustomSizedTexture(int x, int y, float u, float v, int width, int height, float texW, float texH) {
        var gui = RenderContext.gui();
        if (gui == null) return;
        RenderContext.mcc$flushGui(gui);
        gui.blit(RenderContext.texture(), x, y, u, v, width, height, (int) texW, (int) texH);
    }

    /** 1.7.10's options background (the dirt tile); {@code textures/gui/options_background.png} is gone, the block texture is the same image. */
    public static final net.minecraft.resources.ResourceLocation MCC_OPTIONS_BACKGROUND = net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/block/dirt.png");

    /**
     * Tiles the options background over a rectangle as 1.7.10's lists did with the Tessellator: 32 screen pixels per tile, the texture
     * moved up by {@code vScroll} pixels, tinted with {@code rgb}.
     */
    public static void mcc$drawOptionsBackground(int x1, int y1, int x2, int y2, float vScroll, int rgb) {
        var gui = RenderContext.gui();
        if (gui == null || x2 <= x1 || y2 <= y1) return;
        int saved = RenderContext.argb();
        gui.setColor((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F, 1.0F);
        gui.blit(MCC_OPTIONS_BACKGROUND, x1, y1, x2 - x1, y2 - y1, x1, y1 + vScroll, x2 - x1, y2 - y1, 32, 32);
        gui.setColor((saved >> 16 & 255) / 255.0F, (saved >> 8 & 255) / 255.0F, (saved & 255) / 255.0F, (saved >>> 24) / 255.0F);
    }

    public static void drawScaledCustomSizeModalRect(int x, int y, float u, float v, int uW, int vH, int width, int height, float texW, float texH) {
        var gui = RenderContext.gui();
        if (gui != null) gui.blit(RenderContext.texture(), x, y, width, height, u, v, uW, vH, (int) texW, (int) texH);
    }
}
