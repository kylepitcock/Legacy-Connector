package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** 1.7.10's falling block renderer as mods subclass or instantiate it: the modern renderer of the entity's type draws it, a hosted mod entity as its block. */
public class RenderFallingBlock extends Render {
    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        if (entity instanceof legacyconnector.v1_7_10.net.minecraft.entity.item.EntityFallingBlock f && HostedVanillaDraw.applies(f)) {
            if (f.getBlock() != null) {
                HostedVanillaDraw.block(org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge.toModern(f.getBlock(),
                        legacyconnector.v1_7_10.net.minecraft.entity.item.EntityFallingBlock.mcc$get$metadata(f)), x, y - f.mcc$yShift(), z);
            }
        } else {
            RenderModernEntity.INSTANCE.doRender(entity, x, y, z, yaw, partialTicks);
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return null;
    }
}
