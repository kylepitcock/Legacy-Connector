package org.kylepitcock.legacyconnector.v1_12_2.client;

import com.mojang.blaze3d.vertex.PoseStack;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.OpenGlHelper;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.Tessellator;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureManager;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.AABB;
import org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity;
import org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext;

/**
 * Draws a hosted 1.12.2 tile entity with the TileEntitySpecialRenderer bound to its class: the legacy renderer runs inside a world
 * render context with the block's light as the lightmap coordinates vanilla set, and gets the block's offset from the camera as its
 * x, y, z, as 1.12 passed them (see {@link #render}).
 */
public final class LegacyBlockEntityRenderer1122 implements BlockEntityRenderer<Legacy1122BlockEntity> {
    /** Farther than any block the camera draws: the block is not where the camera sees it (contraptions, sub-levels). */
    private static final double FAR = 4096;

    /**
     * 1.12 called the renderer with the block's position relative to the camera and the matrix at the camera; renderers translate by
     * x, y, z themselves and some use them for more: OpenComputers' screens draw their text only when the camera is in front
     * (a dot product of the facing and x, y, z), so with 0, 0, 0 a screen facing north or west never showed its text. The pose is moved
     * back by the offset, which the renderer's own translate undoes, as the 1.7.10 renderer does.
     */
    @Override
    public void render(Legacy1122BlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        TileEntity te = be.legacy();
        if (te == null) return;
        TileEntityRendererDispatcher dispatcher = TileEntityRendererDispatcher.instance;
        TileEntitySpecialRenderer<TileEntity> renderer = dispatcher.getRenderer(te);
        if (renderer == null) return;
        if (dispatcher.renderEngine == null) dispatcher.renderEngine = TextureManager.mcc$instance();
        // the frame's viewer and its position, as 1.12 set them before drawing tile entities: renderers read rendererDispatcher.entity
        // (devices that highlight the part the player aims at threw on it and drew nothing)
        var mc = legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft();
        dispatcher.prepare(te.getWorld(), dispatcher.renderEngine, null, mc == null ? null : mc.getRenderViewEntity(), null, partialTick);
        var cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double x = be.getBlockPos().getX() - cam.x, y = be.getBlockPos().getY() - cam.y, z = be.getBlockPos().getZ() - cam.z;
        if (Math.abs(x) > FAR || Math.abs(y) > FAR || Math.abs(z) > FAR || org.kylepitcock.legacyconnector.core.VirtualLevels.isVirtual(be.getLevel())) {
            // the pose already places the block (a moving contraption, a sub-level far out): its translation is the offset from the camera
            var m = pose.last().pose();
            x = m.m30();
            y = m.m31();
            z = m.m32();
        }
        RenderContext.beginWorld(pose, buffers, light, overlay);
        boolean pushed = false;
        try {
            pose.pushPose();
            pushed = true;
            pose.translate(-x, -y, -z);
            Tessellator.mcc$reset();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >>> 16);
            // 1.12 drew tile entities in two passes, the solid one (0) and, for those that asked with shouldRenderInPass(1), the translucent
            // one, and renderers ask MinecraftForgeClient.getRenderPass() which one it is (Techguns' reaction chamber draws its item in pass 0
            // and its fluid and beam in pass 1; with no pass set it drew neither)
            for (int pass = 0; pass < 2; pass++) {
                boolean drawn;
                try {
                    drawn = te.shouldRenderInPass(pass);
                } catch (RuntimeException | LinkageError e) {
                    drawn = pass == 0;
                }
                if (!drawn) continue;
                legacyconnector.v1_12_2.net.minecraftforge.client.ForgeHooksClient.setRenderPass(pass);
                if (pass > 0) {
                    Tessellator.mcc$reset();
                    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 0xFFFF, light >>> 16);
                }
                dispatcher.render(te, x, y, z, partialTick, -1, 1.0F);
            }
        } finally {
            legacyconnector.v1_12_2.net.minecraftforge.client.ForgeHooksClient.setRenderPass(-1);
            Tessellator.mcc$reset();
            RenderContext.end();
            // our push: the end of the frame only pops what legacy code pushed through GL11
            if (pushed && !pose.clear()) pose.popPose();
        }
    }

    /** Legacy renderers may draw well outside their block (vanilla checked TileEntity.getRenderBoundingBox, infinite for many). */
    @Override
    public boolean shouldRenderOffScreen(Legacy1122BlockEntity be) {
        TileEntity te = be.legacy();
        if (te == null) return false;
        TileEntitySpecialRenderer<TileEntity> renderer = TileEntityRendererDispatcher.instance.getRenderer(te);
        return renderer != null && renderer.isGlobalRenderer(te);
    }

    @Override
    public int getViewDistance() {
        return 64;
    }

    /**
     * 1.12.2's distance cull (TileEntityRendererDispatcher.render): drawn while {@code getDistanceSq(camera)} is below
     * {@code getMaxRenderDistanceSquared()}, 64 blocks unless the tile entity says otherwise.
     */
    @Override
    public boolean shouldRender(Legacy1122BlockEntity be, net.minecraft.world.phys.Vec3 camera) {
        TileEntity te = be.legacy();
        if (te == null) return false;
        if (org.kylepitcock.legacyconnector.core.VirtualLevels.isVirtual(be.getLevel())) return BlockEntityRenderer.super.shouldRender(be, camera);
        try {
            return te.getDistanceSq(camera.x, camera.y, camera.z) < te.getMaxRenderDistanceSquared();
        } catch (RuntimeException | LinkageError e) {
            return BlockEntityRenderer.super.shouldRender(be, camera);
        }
    }

    /**
     * The frustum cull box: the block and its neighbours (renderers draw a little outside their block) together with the tile
     * entity's own {@code getRenderBoundingBox()}, which vanilla 1.12.2 culled with (infinite for beacons and big multiblock renderers).
     */
    @Override
    public AABB getRenderBoundingBox(Legacy1122BlockEntity be) {
        var p = be.getBlockPos();
        AABB around = new AABB(p.getX() - 1, p.getY() - 1, p.getZ() - 1, p.getX() + 2, p.getY() + 2, p.getZ() + 2);
        TileEntity te = be.legacy();
        if (te == null || org.kylepitcock.legacyconnector.core.VirtualLevels.isVirtual(be.getLevel())) return around;
        try {
            var box = te.getRenderBoundingBox();
            if (box == null) return around;
            if (Double.isInfinite(box.minX) || Double.isInfinite(box.minY) || Double.isInfinite(box.minZ) || Double.isInfinite(box.maxX)
                    || Double.isInfinite(box.maxY) || Double.isInfinite(box.maxZ)) return AABB.INFINITE;
            return around.minmax(new AABB(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
        } catch (RuntimeException | LinkageError e) {
            return around;
        }
    }
}
