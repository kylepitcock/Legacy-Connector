package legacyconnector.v1_12_2.net.minecraft.client.renderer.entity.layers;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.BlockRendererDispatcher;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.GlStateManager;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.OpenGlHelper;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.entity.RenderEnderman;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureMap;
import legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityEnderman;

/** Draw the block an enderman is carrying in the legacy model's hands. */
public class LayerHeldBlock implements LayerRenderer<EntityEnderman> {
    private final RenderEnderman endermanRenderer;
    public LayerHeldBlock(RenderEnderman renderer) { this.endermanRenderer = renderer; }

    @Override
    public void doRenderLayer(EntityEnderman entity, float swing, float amount, float partialTicks, float age, float yaw, float pitch, float scale) {
        var state = entity.getHeldBlockState();
        if (state == null) return;
        GlStateManager.pushMatrix();
        GlStateManager.enableRescaleNormal();
        try {
            GlStateManager.translate(0.0F, 0.6875F, -0.75F);
            GlStateManager.rotate(20.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(45.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(0.25F, 0.1875F, 0.25F);
            GlStateManager.scale(-0.5F, -0.5F, 0.5F);
            int light = entity.getBrightnessForRender();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            endermanRenderer.bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            BlockRendererDispatcher.mcc$instance().renderBlockBrightness(state, 1.0F);
        } finally {
            GlStateManager.disableRescaleNormal();
            GlStateManager.popMatrix();
        }
    }

    @Override public boolean shouldCombineTextures() { return false; }
}
