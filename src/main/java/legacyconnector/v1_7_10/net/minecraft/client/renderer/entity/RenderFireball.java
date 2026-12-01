package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext;

/**
 * 1.7.10's fireball renderer (ghast and blaze fireballs, mod fireballs registered with it): the fire charge icon as a full-bright
 * billboard, {@code field_77002_a} times the size of a thrown item (2.0 large, 0.5 small). Drawn like the modern thrown-item
 * renderer of fireballs (which uses 3.0 and 0.75 for the same two).
 */
public class RenderFireball extends Render {
    private final float field_77002_a;

    public RenderFireball(float scale) {
        this.field_77002_a = scale;
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        var pose = RenderContext.pose();
        if (pose == null) return;
        var mc = net.minecraft.client.Minecraft.getInstance();
        float scale = 1.5F * field_77002_a;
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(scale, scale, scale);
        pose.mulPose(mc.gameRenderer.getMainCamera().rotation());
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
        mc.getItemRenderer().renderStatic(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIRE_CHARGE),
                net.minecraft.world.item.ItemDisplayContext.GROUND, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, pose, RenderContext.buffers(),
                (net.minecraft.world.level.Level) (Object) mc.level, 0);
        pose.popPose();
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return null;
    }
}
