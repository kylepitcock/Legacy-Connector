package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.model.ModelEnderman;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.monster.EntityEnderman;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_7_10.org.lwjgl.opengl.GL11;

/**
 * 1.7.10's enderman renderer (also the base of mod endermen): the enderman model and texture and the glowing eyes as a render pass; the
 * carried block is not drawn. Mod subclasses override the typed {@code getEntityTexture(EntityEnderman)} / {@code shouldRenderPass(EntityEnderman,..)}
 * and call them through {@code super}.
 */
public class RenderEnderman extends RenderLiving {
    private static final ResourceLocation endermanEyesTexture = new ResourceLocation("textures/entity/enderman/enderman_eyes.png");
    private static final ResourceLocation endermanTextures = new ResourceLocation("textures/entity/enderman/enderman.png");

    public RenderEnderman() {
        super(new ModelEnderman(), 0.5F);
        setRenderPassModel(new ModelEnderman());
    }

    protected ResourceLocation getEntityTexture(EntityEnderman enderman) {
        return endermanTextures;
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return entity instanceof EntityEnderman enderman ? getEntityTexture(enderman) : endermanTextures;
    }

    /** Pass 0 draws the glowing eyes (additive); pass 1 restores the state. */
    protected int shouldRenderPass(EntityEnderman enderman, int pass, float partialTicks) {
        if (pass == 0) {
            bindTexture(endermanEyesTexture);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDepthMask(!enderman.isInvisible());
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            return 1;
        }
        if (pass == 1) {
            GL11.glDepthMask(true);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glEnable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_BLEND);
        }
        return -1;
    }

    @Override
    protected int shouldRenderPass(EntityLivingBase entity, int pass, float partialTicks) {
        return entity instanceof EntityEnderman enderman ? shouldRenderPass(enderman, pass, partialTicks) : -1;
    }
}
