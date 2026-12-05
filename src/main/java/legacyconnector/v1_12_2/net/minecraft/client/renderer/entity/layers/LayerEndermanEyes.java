package legacyconnector.v1_12_2.net.minecraft.client.renderer.entity.layers;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.GlStateManager;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.OpenGlHelper;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.entity.RenderEnderman;
import legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityEnderman;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** Full-bright additive eye layer used by the legacy enderman model. */
public class LayerEndermanEyes implements LayerRenderer<EntityEnderman> {
    private static final ResourceLocation RES_ENDERMAN_EYES = new ResourceLocation("textures/entity/enderman/enderman_eyes.png");
    private final RenderEnderman endermanRenderer;
    public LayerEndermanEyes(RenderEnderman renderer) { this.endermanRenderer = renderer; }

    @Override
    public void doRenderLayer(EntityEnderman entity, float swing, float amount, float partialTicks, float age, float yaw, float pitch, float scale) {
        endermanRenderer.bindTexture(RES_ENDERMAN_EYES);
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(!entity.isInvisible());
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 61680, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        try {
            endermanRenderer.getMainModel().render(entity, swing, amount, age, yaw, pitch, scale);
        } finally {
            endermanRenderer.setLightmap(entity);
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();
            GlStateManager.enableAlpha();
        }
    }

    @Override public boolean shouldCombineTextures() { return false; }
}
