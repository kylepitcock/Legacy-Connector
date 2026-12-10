package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.SubscribeEvent;
import legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer;
import legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent;
import legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

/** Verifies {@link RenderPlayer#doRender} posts {@code RenderPlayerEvent.Pre}/{@code Post} and honors cancellation and re-entrancy. */
class RenderPlayerEventCancelTest {
    public static final class RecordingListener {
        boolean cancelPre;
        int preCount;
        int postCount;

        @SubscribeEvent
        public void onPre(RenderPlayerEvent.Pre e) {
            preCount++;
            if (cancelPre) e.setCanceled(true);
        }

        @SubscribeEvent
        public void onPost(RenderPlayerEvent.Post e) {
            postCount++;
        }
    }

    @Test
    void postsPreAndPostAndSkipsPostWhenCanceledOrReentrant() throws Exception {
        var f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);
        AbstractClientPlayer player = (AbstractClientPlayer) unsafe.allocateInstance(
                legacyconnector.v1_7_10.net.minecraft.client.entity.EntityPlayerSP.class);

        RenderPlayer renderer = (RenderPlayer) unsafe.allocateInstance(RenderPlayer.class);
        RecordingListener listener = new RecordingListener();
        MinecraftForge.EVENT_BUS.register(listener);
        try {
            listener.cancelPre = true;
            renderer.doRender(player, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F);
            assertEquals(1, listener.preCount);
            assertEquals(0, listener.postCount);
            assertFalse(RenderPlayer.mcc$inRenderPlayerEvent);

            listener.cancelPre = false;
            renderer.doRender(player, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F);
            assertEquals(2, listener.preCount);
            assertEquals(1, listener.postCount);
            assertFalse(RenderPlayer.mcc$inRenderPlayerEvent);

            RenderPlayer.mcc$inRenderPlayerEvent = true;
            try {
                renderer.doRender(player, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F);
            } finally {
                RenderPlayer.mcc$inRenderPlayerEvent = false;
            }
            assertEquals(2, listener.preCount);
            assertEquals(1, listener.postCount);
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }
    }
}
