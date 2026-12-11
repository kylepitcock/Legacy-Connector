package org.kylepitcock.legacyconnector.v1_7_10.client;

import java.util.function.Supplier;

/**
 * Drawing an ore's deepslate variant with the mod's own block renderer. The renderer is the stone ore's: it asks the block for the stone ore's
 * icons (and often draws vanilla stone under an overlay). While it runs for the variant, those icons answer with the atlas position of their
 * deepslate form ({@link OreBackgrounds#deepslateSprite}). Without this the variant was a plain cube of its first texture, which for a
 * renderer that composes several layers is a see-through overlay (Railcraft's sulfur ore, XyCraft's ores).
 */
public final class DeepSprites {
    private static final ThreadLocal<Boolean> ACTIVE = new ThreadLocal<>();

    private DeepSprites() {}

    /** Runs {@code draw} with deepslate icons when {@code deep}. */
    public static <T> T draw(boolean deep, Supplier<T> draw) {
        if (!deep || ACTIVE.get() != null) return draw.get();
        ACTIVE.set(Boolean.TRUE);
        try {
            return draw.get();
        } finally {
            ACTIVE.remove();
        }
    }

    /** The sprite whose atlas position an icon of {@code sprite} reports now. */
    public static String sprite(String sprite) {
        return ACTIVE.get() == null ? sprite : OreBackgrounds.deepslateSprite(sprite);
    }
}
