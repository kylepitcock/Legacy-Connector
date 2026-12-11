package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.model.ModelSpider;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** Spider renderer (also the base of mod spiders). */
public class RenderSpider extends RenderLiving {
    private static final ResourceLocation SPIDER = new ResourceLocation("textures/entity/spider/spider.png");

    public RenderSpider() {
        super(new ModelSpider(), 1.0F);
        setRenderPassModel(new ModelSpider());
    }

    protected int shouldRenderPass(legacyconnector.v1_7_10.net.minecraft.entity.monster.EntitySpider spider, int pass, float partialTicks) {
        return -1;
    }

    @Override
    protected int shouldRenderPass(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, int pass, float partialTicks) {
        return entity instanceof legacyconnector.v1_7_10.net.minecraft.entity.monster.EntitySpider spider ? shouldRenderPass(spider, pass, partialTicks) : -1;
    }

    /** 1.7.10's typed overload, the one a mod's subclass overrides to give its mob its own skin. */
    protected ResourceLocation getEntityTexture(legacyconnector.v1_7_10.net.minecraft.entity.monster.EntitySpider spider) {
        return SPIDER;
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return entity instanceof legacyconnector.v1_7_10.net.minecraft.entity.monster.EntitySpider spider ? getEntityTexture(spider) : SPIDER;
    }
}
