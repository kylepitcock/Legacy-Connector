package legacyconnector.v1_12_2.net.minecraft.client.renderer.entity;

import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.client.model.ModelEnderman;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.entity.layers.LayerEndermanEyes;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.entity.layers.LayerHeldBlock;
import legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityEnderman;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** The 1.12 enderman model and layers, including its carried block and screaming pose. */
public class RenderEnderman extends RenderLiving<EntityEnderman> {
    private static final ResourceLocation ENDERMAN_TEXTURES = new ResourceLocation("textures/entity/enderman/enderman.png");
    private final Random rnd = new Random();

    public RenderEnderman(RenderManager renderManagerIn) {
        super(renderManagerIn, new ModelEnderman(0.0F), 0.5F);
        addLayer(new LayerEndermanEyes(this));
        addLayer(new LayerHeldBlock(this));
    }

    @Override public ModelEnderman getMainModel() { return (ModelEnderman) super.getMainModel(); }

    @Override
    public void doRender(EntityEnderman entity, double x, double y, double z, float yaw, float partialTicks) {
        ModelEnderman model = getMainModel();
        model.isCarrying = entity.getHeldBlockState() != null;
        model.isAttacking = entity.isScreaming();
        if (model.isAttacking) {
            x += rnd.nextGaussian() * 0.02D;
            z += rnd.nextGaussian() * 0.02D;
        }
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override protected ResourceLocation getEntityTexture(EntityEnderman entity) { return ENDERMAN_TEXTURES; }
}
