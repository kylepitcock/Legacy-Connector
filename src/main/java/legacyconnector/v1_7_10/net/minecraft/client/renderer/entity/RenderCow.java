package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.model.ModelBase;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** Cow renderer (also the base of mod cows). */
public class RenderCow extends RenderLiving {
    private static final ResourceLocation COW = new ResourceLocation("textures/entity/cow/cow.png");

    public RenderCow(ModelBase model, float shadowSize) {
        super(model, shadowSize);
    }

    /** 1.7.10's typed overload, the one a mod's subclass overrides to give its mob its own skin. */
    protected ResourceLocation getEntityTexture(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityCow cow) {
        return COW;
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return entity instanceof legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityCow cow ? getEntityTexture(cow) : COW;
    }
}
