package org.kylepitcock.legacyconnector.v1_7_10.client;

import legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition;
import legacyconnector.v1_7_10.net.minecraft.util.Vec3;
import legacyconnector.v1_7_10.net.minecraftforge.client.event.DrawBlockHighlightEvent;
import legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderWorldLastEvent;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.CoremodSites;
import legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge;

/**
 * World-render events for legacy mods: {@link RenderWorldLastEvent} once the level is drawn (overlays draw in world space
 * relative to the camera, as 1.7.10 code did with {@code RenderManager.renderPosX}) and {@link DrawBlockHighlightEvent}.
 */
public final class RenderEvents1710 {
    private RenderEvents1710() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RenderEvents1710::onStage);
        NeoForge.EVENT_BUS.addListener(RenderEvents1710::onHighlight);
        // legacy code reads the movement keys as plain fields of thePlayer.movementInput: mirror them before the client tick handlers run
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, (net.neoforged.neoforge.client.event.ClientTickEvent.Pre e) -> {
            var local = Minecraft.getInstance().player;
            if (local != null && EntityBridge.wrap(local) instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.EntityPlayerSP sp) sp.mcc$syncInput();
        });
    }

    private static void onStage(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            legacyconnector.v1_7_10.net.minecraft.client.renderer.ActiveRenderInfo.mcc$update(e.getCamera().getYRot(), e.getCamera().getXRot());
            var window = Minecraft.getInstance().getWindow();
            legacyconnector.v1_7_10.net.minecraft.client.renderer.ActiveRenderInfo.mcc$updateMatrices(
                    e.getModelViewMatrix(), e.getProjectionMatrix(), window.getWidth(), window.getHeight());
            legacyconnector.v1_7_10.net.minecraft.util.Timer.mcc$frame(e.getPartialTick().getGameTimeDeltaPartialTick(false));
            legacyconnector.v1_7_10.net.minecraft.client.Minecraft.debugFPS = Minecraft.getInstance().getFps();
            // the camera, as 1.7.10 cached it every frame: legacy code draws world-space things relative to these (Fisk's
            // Heroes' tentacles, beams and trails were drawn as far from the player as the player is from the world origin)
            var cam = e.getCamera().getPosition();
            RenderManager.renderPosX = cam.x;
            RenderManager.renderPosY = cam.y;
            RenderManager.renderPosZ = cam.z;
            LegacyEntityRenderer.updateRenderManager(cam, null);
            legacyconnector.v1_7_10.net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher.staticPlayerX = cam.x;
            legacyconnector.v1_7_10.net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher.staticPlayerY = cam.y;
            legacyconnector.v1_7_10.net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher.staticPlayerZ = cam.z;
        }
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES && CoremodSites.Client.BEFORE_PARTICLES.listed()) CoremodClientSites.worldStage(e);
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || !MinecraftForge.EVENT_BUS.mcc$hasListeners(RenderWorldLastEvent.class)) return;
        Minecraft mc = Minecraft.getInstance();
        var cam = e.getCamera().getPosition();
        RenderManager.renderPosX = cam.x;
        RenderManager.renderPosY = cam.y;
        RenderManager.renderPosZ = cam.z;
        var buffers = mc.renderBuffers().bufferSource();
        // Camera-relative and turned to the camera: at this stage neither the pose stack nor RenderSystem's model-view matrix
        // holds the camera rotation (only the event's model-view does), so everything legacy code drew here was unrotated
        // (Thaumcraft's particles and beams appeared turned by the camera's pitch and yaw, away from where they belong).
        var pose = new com.mojang.blaze3d.vertex.PoseStack();
        pose.last().pose().set(e.getModelViewMatrix());
        pose.last().normal().set(new org.joml.Matrix3f(e.getModelViewMatrix()));
        RenderContext.beginWorld(pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        RenderContext.disableLightmap();
        try {
            MinecraftForge.EVENT_BUS.post(new RenderWorldLastEvent(legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft().renderGlobal,
                    e.getPartialTick().getGameTimeDeltaPartialTick(false)));
        } catch (RuntimeException | LinkageError ex) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Render").warn("A RenderWorldLastEvent handler failed: {}", ex.toString());
        } finally {
            RenderContext.end();
            buffers.endBatch();
        }
    }

    private static void onHighlight(RenderHighlightEvent.Block e) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getBlockState(e.getTarget().getBlockPos()).getBlock() instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter b
                && b.hidesOutline(level, e.getTarget().getBlockPos())) {
            e.setCanceled(true); // an aura node is targetable but has no outline, as in 1.7.10
        }
        if (!MinecraftForge.EVENT_BUS.mcc$hasListeners(DrawBlockHighlightEvent.class) || Minecraft.getInstance().player == null) return;
        var hit = e.getTarget();
        var pos = hit.getBlockPos();
        var at = hit.getLocation();
        MovingObjectPosition target = new MovingObjectPosition(pos.getX(), pos.getY(), pos.getZ(), hit.getDirection().get3DDataValue(),
                Vec3.createVectorHelper(at.x, at.y, at.z));
        EntityPlayer player = (EntityPlayer) EntityBridge.wrap(Minecraft.getInstance().player);
        ItemStack held = ItemStack.mcc$wrap(Minecraft.getInstance().player.getMainHandItem());
        var legacy = new DrawBlockHighlightEvent(legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft().renderGlobal, player, target, 0, held,
                Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        // Handlers draw in world space relative to the camera (Thaumcraft's goggles show the aspects of a jar or crucible
        // over it): without a render context their drawing went nowhere.
        var cam = e.getCamera().getPosition();
        RenderManager.renderPosX = cam.x;
        RenderManager.renderPosY = cam.y;
        RenderManager.renderPosZ = cam.z;
        // The last block entity's batch is usually still pending here. A handler changes the real GL state first (Thermal Dynamics' cover and
        // servo previews switch the depth mask off) and its first draw then flushed that batch under it: strongboxes turned see-through (#311)
        if (e.getMultiBufferSource() instanceof net.minecraft.client.renderer.MultiBufferSource.BufferSource pending) pending.endLastBatch();
        RenderContext.beginWorld(e.getPoseStack(), e.getMultiBufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        RenderContext.disableLightmap();
        try {
            if (MinecraftForge.EVENT_BUS.post(legacy)) e.setCanceled(true);
        } catch (RuntimeException | LinkageError ex) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Render").warn("A DrawBlockHighlightEvent handler failed: {}", ex.toString());
        } finally {
            RenderContext.end();
        }
    }
}
