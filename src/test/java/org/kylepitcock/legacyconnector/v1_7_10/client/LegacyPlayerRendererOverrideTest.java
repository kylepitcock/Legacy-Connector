package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Map;
import legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer;
import legacyconnector.v1_7_10.net.minecraft.client.entity.EntityPlayerSP;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.Render;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Verifies {@link LegacyPlayerRendererOverride#resolveRenderer} honors renderers on concrete player subclasses. */
class LegacyPlayerRendererOverrideTest {
    private static class DummyViewPlayer extends EntityPlayerSP {
        DummyViewPlayer() {
            super(null);
        }
    }

    private static final class NoOpRender extends Render {
        @Override
        public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {}

        @Override
        public ResourceLocation getEntityTexture(Entity entity) {
            return null;
        }
    }

    @Test
    void resolvesConcreteSubclassRendererBeforeBaseAndIgnoresVanillaRenderPlayer() throws Exception {
        var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) f.get(null);
        Render dummyRenderer = (Render) unsafe.allocateInstance(NoOpRender.class);
        Render baseRenderer = (Render) unsafe.allocateInstance(NoOpRender.class);
        Render vanillaPlayerRenderer = (RenderPlayer) unsafe.allocateInstance(RenderPlayer.class);

        Map<Class<?>, Render> specific = Map.of(
                DummyViewPlayer.class, dummyRenderer,
                EntityPlayer.class, vanillaPlayerRenderer);
        assertSame(dummyRenderer, LegacyPlayerRendererOverride.resolveRenderer(DummyViewPlayer.class, specific::get));

        Map<Class<?>, Render> fallback = Map.of(
                AbstractClientPlayer.class, baseRenderer);
        assertSame(baseRenderer, LegacyPlayerRendererOverride.resolveRenderer(DummyViewPlayer.class, fallback::get));

        Map<Class<?>, Render> onlyVanilla = Map.of(
                EntityPlayer.class, vanillaPlayerRenderer);
        assertNull(LegacyPlayerRendererOverride.resolveRenderer(DummyViewPlayer.class, onlyVanilla::get));
    }
}
