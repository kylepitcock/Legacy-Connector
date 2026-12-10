package org.kylepitcock.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.vertex.PoseStack;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.Render;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge;
import org.slf4j.LoggerFactory;

/**
 * A legacy mod that REPLACED the player renderer ({@code RenderingRegistry.registerEntityRenderingHandler(EntityPlayer.class, new MyRenderPlayer())}, a
 * {@code RenderPlayer} subclass: player-model and render add-ons) draws every player itself in 1.7.10. The modern player renderer knows nothing of the
 * registration, so the mod's renderer never ran. This draws the player with the registered renderer, at the camera-relative position 1.7.10 passed, and
 * the caller cancels the modern draw; when the renderer throws the modern player is drawn instead (and the renderer is dropped after repeated failures).
 */
public final class LegacyPlayerRendererOverride {
    private static final int MAX_FAILURES = 5;
    private static int failures;
    private static boolean logged;

    private LegacyPlayerRendererOverride() {}

    /** The renderer a mod registered for players, or null (vanilla's own, none, or one that failed repeatedly). */
    public static Render registered() {
        if (failures >= MAX_FAILURES) return null;
        return resolveRenderer(legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer.class,
                RenderManager.instance::registeredRenderer);
    }

    /**
     * The renderer a mod registered for this player's legacy class or any {@code EntityPlayer} superclass of it
     * (e.g. a no-op renderer registered for a camera/view dummy player subclass).
     */
    public static Render registered(Player player) {
        if (failures >= MAX_FAILURES) return null;
        if (player != null && EntityBridge.wrap(player) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer legacy) {
            return resolveRenderer(legacy.getClass(), RenderManager.instance::registeredRenderer);
        }
        return registered();
    }

    static Render resolveRenderer(Class<?> legacyClass, java.util.function.Function<Class<?>, Render> lookup) {
        for (Class<?> c = legacyClass; c != null && legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.class.isAssignableFrom(c); c = c.getSuperclass()) {
            Render r = lookup.apply(c);
            if (r != null && !(r instanceof RenderPlayer && r.getClass() == RenderPlayer.class)) return r;
        }
        return null;
    }

    /**
     * Draws the player through the registered renderer. {@code at} is the camera-relative position of the modern pose (index 3 set when it is the world
     * pose: the inventory preview and other GUI draws keep the modern renderer). Returns whether the mod's renderer drew it.
     */
    public static boolean draw(Player player, float partial, PoseStack pose, MultiBufferSource buffers, int light, double[] at) {
        if (at.length < 4 || at[3] == 0) return false;
        Render renderer = registered(player);
        if (renderer == null) return false;
        if (!(EntityBridge.wrap(player) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer legacy)) return false;
        var cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        LegacyEntityRenderer.updateRenderManager(cam, player);
        pose.pushPose();
        // the legacy renderer translates by the camera-relative position itself, from the camera
        pose.last().pose().identity();
        pose.last().normal().identity();
        RenderContext.beginWorld(pose, buffers, light, OverlayTexture.NO_OVERLAY);
        try {
            double y = at[1] + legacy.yOffset;
            renderer.doRender(legacy, at[0], y, at[2], Mth.lerp(partial, player.yRotO, player.getYRot()), partial);
            failures = 0;
            if (!logged) {
                logged = true;
                LoggerFactory.getLogger("LegacyConnector/Render").info("Players are drawn by the legacy renderer {} a mod registered for EntityPlayer", renderer.getClass().getName());
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            if (failures++ < 2) LoggerFactory.getLogger("LegacyConnector/Render").warn("The player renderer {} a mod registered failed; the modern player is drawn instead", renderer.getClass().getName(), e);
            return false;
        } finally {
            RenderContext.end();
            pose.popPose();
        }
    }
}
