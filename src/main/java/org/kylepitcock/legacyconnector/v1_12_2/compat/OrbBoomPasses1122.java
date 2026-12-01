package org.kylepitcock.legacyconnector.v1_12_2.compat;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.entity.Render;

/**
 * Mod-specific (srparasites): its orb shockwave writes an opaque sphere to depth, then draws an additive shell with depth writes off, and is
 * far larger than the entity's box. Its renderer is drawn with exact depth state and never culled. Ported from Paojiao134's fork.
 */
public final class OrbBoomPasses1122 {
    private static final String RENDERER = "com.dhanantry.scapeandrunparasites.client.renderer.entity.misc.RenderOrbBoom";

    private OrbBoomPasses1122() {}

    public static boolean needed(Render<?> renderer) {
        return renderer != null && renderer.getClass().getName().equals(RENDERER);
    }
}
