package legacyconnector.v1_7_10.net.minecraft.client.renderer.tileentity;

import legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.Render;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderModernEntity;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** 1.7.10's ender crystal renderer (mods register it for their own crystal entities): the modern renderer draws vanilla crystals. */
public class RenderEnderCrystal extends Render {
    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        if (entity instanceof legacyconnector.v1_7_10.net.minecraft.entity.item.EntityEnderCrystal c
                && legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.HostedVanillaDraw.applies(c)) {
            legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.HostedVanillaDraw.enderCrystal(
                    legacyconnector.v1_7_10.net.minecraft.entity.item.EntityEnderCrystal.mcc$get$innerRotation(c), x, y - c.mcc$yShift(), z, partialTicks);
        } else {
            RenderModernEntity.INSTANCE.doRender(entity, x, y, z, yaw, partialTicks);
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return null;
    }
}
