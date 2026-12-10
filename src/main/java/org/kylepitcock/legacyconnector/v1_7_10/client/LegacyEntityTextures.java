package org.kylepitcock.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.LoggerFactory;

/**
 * Vanilla entity textures legacy renderers bind by path that 1.16 replaced by a texture of another layout. {@code textures/entity/zombie_pigman.png}
 * was a biped skin; the zombified piglin's texture has the same body, arms and legs, but a 10 wide head and the snout as a box of its own. Legacy
 * renderers draw a biped model with it (Techguns' zombie pigman soldier), so the old sheet is composed once from the modern one: the head cropped
 * to 8 wide with the snout painted on the face, the hat layer (the piglin's ears and snout) left empty. 1.12's sheet is 64x64, 1.7.10's 64x32.
 */
public final class LegacyEntityTextures {
    private static final ResourceLocation PIGLIN = ResourceLocation.withDefaultNamespace("textures/entity/piglin/zombified_piglin.png");
    /** The composed sheets (in the vanilla namespace, so the location is never cached as a plain mod texture). */
    public static final ResourceLocation PIGMAN_64 = ResourceLocation.withDefaultNamespace("textures/entity/legacy/zombie_pigman_64.png");
    public static final ResourceLocation PIGMAN_32 = ResourceLocation.withDefaultNamespace("textures/entity/legacy/zombie_pigman_32.png");
    private static boolean done64;
    private static boolean done32;

    private LegacyEntityTextures() {}

    /** The legacy zombie pigman sheet of the given height (64 for 1.12, 32 for 1.7.10), composed the first time it is asked for on the render thread. */
    public static ResourceLocation pigman(int height) {
        boolean tall = height >= 64;
        ResourceLocation location = tall ? PIGMAN_64 : PIGMAN_32;
        if ((tall ? done64 : done32) || !RenderSystem.isOnRenderThread()) return location;
        if (tall) done64 = true;
        else done32 = true;
        var resource = Minecraft.getInstance().getResourceManager().getResource(PIGLIN);
        if (resource.isEmpty()) return location;
        try (InputStream in = resource.get().open(); NativeImage piglin = NativeImage.read(in)) {
            int s = piglin.getWidth() / 64; // a resource pack's larger texture keeps its scale
            NativeImage sheet = new NativeImage(NativeImage.Format.RGBA, 64 * s, (tall ? 64 : 32) * s, true);
            // body, arms and legs (rows 16-32 on both layouts; 1.12's lower half holds nothing a biped reads but keeps the second layers)
            copy(piglin, sheet, 0, 16, 0, 16, 64, (tall ? 64 : 32) - 16, s);
            // the head: piglin box 10x8x8 at (0, 0), biped 8x8x8 at (0, 0); the 10 wide faces lose a column on each side
            copy(piglin, sheet, 9, 0, 8, 0, 8, 8, s);   // top
            copy(piglin, sheet, 19, 0, 16, 0, 8, 8, s); // bottom
            copy(piglin, sheet, 0, 8, 0, 8, 8, 8, s);   // right
            copy(piglin, sheet, 9, 8, 8, 8, 8, 8, s);   // front
            copy(piglin, sheet, 18, 8, 16, 8, 8, 8, s); // left
            copy(piglin, sheet, 27, 8, 24, 8, 8, 8, s); // back
            // the snout's front face (box 4x4x1 at (31, 1)) on the lower middle of the face
            copy(piglin, sheet, 32, 2, 10, 12, 4, 4, s);
            Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(sheet));
        } catch (java.io.IOException | RuntimeException e) {
            LoggerFactory.getLogger("LegacyConnector/Textures").warn("Could not compose the legacy zombie pigman texture: {}", e.toString());
        }
        return location;
    }

    private static final ResourceLocation BAT = ResourceLocation.withDefaultNamespace("textures/entity/bat.png");
    /** The composed legacy bat sheet (64x64, the layout of 1.7.10's and 1.12's ModelBat). */
    public static final ResourceLocation BAT_LEGACY = ResourceLocation.withDefaultNamespace("textures/entity/legacy/bat_64.png");
    private static boolean doneBat;

    /**
     * The legacy bat sheet. 1.20.5 replaced the bat's model (6x6x6 head, 6x12x6 body, 10x16 and 8x12 wings on a 64x64 sheet) by a small one on a
     * 32x32 sheet, so legacy ModelBat renderers (vanilla's own in the shims, mods' bat-shaped models such as Animal Bikes' bat bike) drew scraps of
     * the new texture. The old sheet is composed once from the modern one: each face of an old box gets the matching face of the new box, scaled
     * (head, ears, body; wings and the tail membrane from the wing tip membrane). Thin edges of the planes stay transparent.
     */
    public static ResourceLocation bat() {
        if (doneBat || !RenderSystem.isOnRenderThread()) return BAT_LEGACY;
        doneBat = true;
        var resource = Minecraft.getInstance().getResourceManager().getResource(BAT);
        if (resource.isEmpty()) return BAT_LEGACY;
        try (InputStream in = resource.get().open(); NativeImage bat = NativeImage.read(in)) {
            int s = Math.max(1, bat.getWidth() / 32);
            NativeImage sheet = new NativeImage(NativeImage.Format.RGBA, 64 * s, 64 * s, true);
            // head: modern 4x3x2 at (0, 7), legacy 6x6x6 at (0, 0)
            box(bat, 0, 7, 4, 3, 2, sheet, 0, 0, 6, 6, 6, s);
            // body: modern 3x5x2 at (0, 0), legacy 6x12x6 at (0, 16)
            box(bat, 0, 0, 3, 5, 2, sheet, 0, 16, 6, 12, 6, s);
            // ears: modern planes 3x5 (front (1, 15), back (4, 15)), legacy 3x4x1 at (24, 0): front (25, 1), back (29, 1)
            scale(bat, 1, 15, 3, 5, sheet, 25, 1, 3, 4, s);
            scale(bat, 4, 15, 3, 5, sheet, 29, 1, 3, 4, s);
            // inner wing: modern wing tip plane 6x8 (front (16, 0), back (22, 0)), legacy 10x16x1 at (42, 0): front (43, 1), back (54, 1)
            scale(bat, 16, 0, 6, 8, sheet, 43, 1, 10, 16, s);
            scale(bat, 22, 0, 6, 8, sheet, 54, 1, 10, 16, s);
            // outer wing: legacy 8x12x1 at (24, 16): front (25, 17), back (34, 17)
            scale(bat, 16, 0, 6, 8, sheet, 25, 17, 8, 12, s);
            scale(bat, 22, 0, 6, 8, sheet, 34, 17, 8, 12, s);
            // tail membrane between the feet: legacy 10x6x1 at (0, 34): front (1, 35), back (12, 35); the wing tip's lower half
            scale(bat, 16, 4, 6, 4, sheet, 1, 35, 10, 6, s);
            scale(bat, 22, 4, 6, 4, sheet, 12, 35, 10, 6, s);
            Minecraft.getInstance().getTextureManager().register(BAT_LEGACY, new DynamicTexture(sheet));
        } catch (java.io.IOException | RuntimeException e) {
            LoggerFactory.getLogger("LegacyConnector/Textures").warn("Could not compose the legacy bat texture: {}", e.toString());
        }
        return BAT_LEGACY;
    }

    /** Maps the six faces of a model box (vanilla box UV layout) of one sheet onto the faces of a box of other dimensions on another, scaled. */
    private static void box(NativeImage from, int fu, int fv, int fw, int fh, int fd, NativeImage to, int tu, int tv, int tw, int th, int td, int s) {
        scale(from, fu + fd, fv, fw, fd, to, tu + td, tv, tw, td, s);                       // top
        scale(from, fu + fd + fw, fv, fw, fd, to, tu + td + tw, tv, tw, td, s);             // bottom
        scale(from, fu, fv + fd, fd, fh, to, tu, tv + td, td, th, s);                       // right
        scale(from, fu + fd, fv + fd, fw, fh, to, tu + td, tv + td, tw, th, s);             // front
        scale(from, fu + fd + fw, fv + fd, fd, fh, to, tu + td + tw, tv + td, td, th, s);   // left
        scale(from, fu + 2 * fd + fw, fv + fd, fw, fh, to, tu + 2 * td + tw, tv + td, tw, th, s); // back
    }

    /** Nearest-neighbour copy of a rectangle (in 1x texture pixels, times the scale s) into a rectangle of another size. */
    private static void scale(NativeImage from, int fx, int fy, int fw, int fh, NativeImage to, int tx, int ty, int tw, int th, int s) {
        for (int y = 0; y < th * s; y++) {
            for (int x = 0; x < tw * s; x++) {
                int sx = fx * s + x * fw / tw, sy = fy * s + y * fh / th, dx = tx * s + x, dy = ty * s + y;
                if (sx < from.getWidth() && sy < from.getHeight() && dx < to.getWidth() && dy < to.getHeight()) to.setPixelRGBA(dx, dy, from.getPixelRGBA(sx, sy));
            }
        }
    }

    private static final ResourceLocation STEVE_WIDE = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
    private static final ResourceLocation ALEX_SLIM = ResourceLocation.withDefaultNamespace("textures/entity/player/slim/alex.png");
    public static final ResourceLocation STEVE_32 = ResourceLocation.withDefaultNamespace("textures/entity/legacy/steve_32.png");
    public static final ResourceLocation ALEX_32 = ResourceLocation.withDefaultNamespace("textures/entity/legacy/alex_32.png");
    private static boolean doneSteve;
    private static boolean doneAlex;

    /** Legacy 64x32 Steve skin cropped from the modern 64x64 wide skin so 1.7.10 {@code ModelBiped} UVs align. */
    public static ResourceLocation steve() {
        if (!doneSteve && RenderSystem.isOnRenderThread()) {
            doneSteve = true;
            cropTopHalf(STEVE_WIDE, STEVE_32, "steve");
        }
        return STEVE_32;
    }

    /** Legacy 64x32 Alex skin cropped from the modern 64x64 slim skin so 1.7.10 {@code ModelBiped} UVs align. */
    public static ResourceLocation alex() {
        if (!doneAlex && RenderSystem.isOnRenderThread()) {
            doneAlex = true;
            cropTopHalf(ALEX_SLIM, ALEX_32, "alex");
        }
        return ALEX_32;
    }

    private static void cropTopHalf(ResourceLocation source, ResourceLocation target, String label) {
        var resource = Minecraft.getInstance().getResourceManager().getResource(source);
        if (resource.isEmpty()) return;
        try (InputStream in = resource.get().open(); NativeImage src = NativeImage.read(in)) {
            int s = Math.max(1, src.getWidth() / 64);
            int targetHeight = Math.min(32 * s, src.getHeight());
            NativeImage sheet = new NativeImage(NativeImage.Format.RGBA, 64 * s, 32 * s, true);
            copy(src, sheet, 0, 0, 0, 0, 64, targetHeight / s, s);
            Minecraft.getInstance().getTextureManager().register(target, new DynamicTexture(sheet));
        } catch (java.io.IOException | RuntimeException e) {
            LoggerFactory.getLogger("LegacyConnector/Textures").warn("Could not compose the legacy {} texture: {}", label, e.toString());
        }
    }

    private static void copy(NativeImage from, NativeImage to, int fx, int fy, int tx, int ty, int w, int h, int s) {
        for (int y = 0; y < h * s; y++) {
            for (int x = 0; x < w * s; x++) {
                int sx = fx * s + x, sy = fy * s + y, dx = tx * s + x, dy = ty * s + y;
                if (sx < from.getWidth() && sy < from.getHeight() && dx < to.getWidth() && dy < to.getHeight()) to.setPixelRGBA(dx, dy, from.getPixelRGBA(sx, sy));
            }
        }
    }
}
