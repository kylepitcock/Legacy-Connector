package legacyconnector.v1_12_2.net.minecraft.client.renderer.entity;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.GlStateManager;
import legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityCaveSpider;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** 1.12.2 cave spider renderer: the spider renderer at 0.7 of the size with the cave spider's skin. */
public class RenderCaveSpider extends RenderSpider<EntityCaveSpider> {
    private static final ResourceLocation CAVE_SPIDER_TEXTURES = new ResourceLocation("textures/entity/spider/cave_spider.png");

    public RenderCaveSpider(RenderManager renderManagerIn) {
        super(renderManagerIn);
        this.shadowSize *= 0.7F;
    }

    @Override
    protected void preRenderCallback(EntityCaveSpider entitylivingbaseIn, float partialTickTime) {
        GlStateManager.scale(0.7F, 0.7F, 0.7F);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCaveSpider entity) {
        return CAVE_SPIDER_TEXTURES;
    }
}
