package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.block.state.BlockState;
import org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext;

/**
 * The vanilla models 1.7.10's renderers drew for a mod entity that extends a vanilla one (a mod's own crystal, explosive or falling
 * block): such an entity is hosted and has no modern counterpart for the modern renderer to draw, so the shim's renderers draw the
 * vanilla look themselves.
 */
public final class HostedVanillaDraw {
    private static EndCrystal crystal;

    private HostedVanillaDraw() {}

    /** Whether the entity is a hosted mod entity and a legacy renderer is drawing right now. */
    public static boolean applies(Entity entity) {
        return entity != null && RenderContext.pose() != null && entity.mcc$entity instanceof org.kylepitcock.legacyconnector.v1_7_10.entity.LegacyHost;
    }

    /** Primed TNT: the block, swelling just before it goes off and flashing white every five ticks. (x, y, z) is the bottom centre. */
    static void primedTnt(int fuse, double x, double y, double z, float partialTicks) {
        var pose = RenderContext.pose();
        pose.pushPose();
        pose.translate(x, y + 0.5D, z);
        float left = fuse - partialTicks + 1.0F;
        if (left < 10.0F) {
            float f = net.minecraft.util.Mth.clamp(1.0F - left / 10.0F, 0.0F, 1.0F);
            f *= f;
            f *= f;
            float s = 1.0F + f * 0.3F;
            pose.scale(s, s, s);
        }
        pose.translate(-0.5D, -0.5D, -0.5D);
        net.minecraft.client.renderer.entity.TntMinecartRenderer.renderWhiteSolidBlock(Minecraft.getInstance().getBlockRenderer(),
                net.minecraft.world.level.block.Blocks.TNT.defaultBlockState(), pose, RenderContext.buffers(), RenderContext.light(), fuse / 5 % 2 == 0);
        pose.popPose();
    }

    /** A block as a falling block shows it. (x, y, z) is the bottom centre. */
    static void block(BlockState state, double x, double y, double z) {
        var pose = RenderContext.pose();
        pose.pushPose();
        pose.translate(x - 0.5D, y, z - 0.5D);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, RenderContext.buffers(), RenderContext.light(),
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /**
     * An ender crystal on its base, spinning with {@code spin}: drawn by the modern renderer on a crystal that only exists for
     * drawing. (x, y, z) is the bottom centre.
     */
    public static void enderCrystal(int spin, double x, double y, double z, float partialTicks) {
        Crystals.draw(spin, x, y, z, partialTicks);
    }

    /** Apart from the outer class: verifying code that uses the client level as a level loads it, which a dedicated server refuses. */
    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    private static final class Crystals {
        private static EndCrystal crystal;

        static void draw(int spin, double x, double y, double z, float partialTicks) {
            var level = Minecraft.getInstance().level;
            if (level == null) return;
            if (crystal == null || crystal.level() != level) crystal = EntityType.END_CRYSTAL.create(level);
            if (crystal == null) return;
            crystal.time = spin;
            var pose = RenderContext.pose();
            pose.pushPose();
            pose.translate(x, y, z);
            Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(crystal).render(crystal, 0.0F, partialTicks, pose, RenderContext.buffers(),
                    RenderContext.light());
            pose.popPose();
        }
    }
}
