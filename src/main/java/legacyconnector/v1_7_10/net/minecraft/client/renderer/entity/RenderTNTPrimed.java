package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.item.EntityTNTPrimed;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** 1.7.10's primed TNT renderer (a mod's explosive extends it and draws its own block): the modern renderer draws vanilla TNT. */
public class RenderTNTPrimed extends Render {
    public void doRender(EntityTNTPrimed tnt, double x, double y, double z, float yaw, float partialTicks) {
        if (HostedVanillaDraw.applies(tnt)) HostedVanillaDraw.primedTnt(tnt.fuse, x, y - tnt.mcc$yShift(), z, partialTicks);
        else RenderModernEntity.INSTANCE.doRender(tnt, x, y, z, yaw, partialTicks);
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        if (entity instanceof EntityTNTPrimed tnt) doRender(tnt, x, y, z, yaw, partialTicks);
        else RenderModernEntity.INSTANCE.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return null;
    }
}
