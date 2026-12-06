package org.kylepitcock.legacyconnector.v1_12_2.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.lang.ref.Cleaner;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.server.packs.resources.ResourceMetadata;

/** A model's private view into a stitched texture. Its coordinates already refer to the block atlas. */
public final class SpriteRegion1122 extends net.minecraft.client.renderer.texture.TextureAtlasSprite {
    private static final Cleaner CLEANER = Cleaner.create();

    private final TextureAtlasSprite source;

    private SpriteRegion1122(TextureAtlasSprite source, SpriteContents contents, int atlasWidth, int atlasHeight) {
        super(TextureAtlas.LOCATION_BLOCKS, contents, atlasWidth, atlasHeight, source.getOriginX(), source.getOriginY());
        this.source = source;
        // The atlas owns the sheet. The model's private view owns its CPU copy for item extrusion and particles.
        CLEANER.register(this, contents::close);
    }

    public TextureAtlasSprite legacySprite() {
        return source;
    }

    @Override public float getU0() { return source.getMinU(); }
    @Override public float getU1() { return source.getMaxU(); }
    @Override public float getV0() { return source.getMinV(); }
    @Override public float getV1() { return source.getMaxV(); }
    @Override public float getU(float u) { return source.getInterpolatedU(u * 16.0f); }
    @Override public float getV(float v) { return source.getInterpolatedV(v * 16.0f); }
    @Override public float getUOffset(float u) { return source.getUnInterpolatedU(u) / 16.0f; }
    @Override public float getVOffset(float v) { return source.getUnInterpolatedV(v) / 16.0f; }

    public static SpriteRegion1122 of(TextureAtlasSprite source) {
        int width = source.getIconWidth();
        int height = source.getIconHeight();
        float u0 = source.getMinU(), u1 = source.getMaxU();
        float v0 = source.getMinV(), v1 = source.getMaxV();
        if (!(0 <= u0 && u0 < u1 && u1 <= 1 && 0 <= v0 && v0 < v1 && v1 <= 1)) return null;
        int atlasWidth = Math.round(width / (u1 - u0));
        int atlasHeight = Math.round(height / (v1 - v0));
        if (Math.abs(u0 * atlasWidth - source.getOriginX()) > 0.5f
                || Math.abs(v0 * atlasHeight - source.getOriginY()) > 0.5f) return null;
        int frames = source.getFrameCount();
        if (frames <= 0) return null;
        int[][] pixels = new int[frames][];
        for (int frame = 0; frame < frames; frame++) {
            int[][] levels = source.getFrameTextureData(frame);
            if (levels == null || levels.length == 0 || levels[0] == null || levels[0].length != (long) width * height) return null;
            pixels[frame] = levels[0];
        }
        NativeImage image = new NativeImage(width, Math.multiplyExact(height, frames), false);
        try {
            for (int frame = 0; frame < frames; frame++) {
                for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
                    int argb = pixels[frame][y * width + x];
                    int abgr = argb & 0xff00ff00 | (argb & 0xff) << 16 | (argb >>> 16 & 0xff);
                    image.setPixelRGBA(x, frame * height + y, abgr);
                }
            }
            var contents = new SpriteContents(Sprites1122.modernName(source.getIconName()), new FrameSize(width, height), image, ResourceMetadata.EMPTY);
            return new SpriteRegion1122(source, contents, atlasWidth, atlasHeight);
        } catch (RuntimeException | Error e) {
            image.close();
            throw e;
        }
    }
}
