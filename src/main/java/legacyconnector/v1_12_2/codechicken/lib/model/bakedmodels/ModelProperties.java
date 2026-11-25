package legacyconnector.v1_12_2.codechicken.lib.model.bakedmodels;

import legacyconnector.v1_12_2.codechicken.lib.util.Copyable;
import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.IBakedModel;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureAtlasSprite;
import legacyconnector.v1_12_2.net.minecraftforge.client.model.ForgeBlockStateV1;
import legacyconnector.v1_12_2.net.minecraftforge.common.model.IModelState;

/** Presentation flags carried alongside the quads a 1.12 bakery generates. */
public class ModelProperties implements Copyable<ModelProperties> {
    public static final ModelProperties DEFAULT_ITEM = new ModelProperties(true, false);
    public static final ModelProperties DEFAULT_BLOCK = new ModelProperties(true, true);

    private final boolean ambientOcclusion;
    private final boolean gui3d;
    private final boolean builtInRenderer;
    private final TextureAtlasSprite particle;

    public ModelProperties(boolean ambientOcclusion, boolean gui3d) {
        this(ambientOcclusion, gui3d, false, null);
    }

    public ModelProperties(boolean ambientOcclusion, boolean gui3d, TextureAtlasSprite particle) {
        this(ambientOcclusion, gui3d, false, particle);
    }

    public ModelProperties(boolean ambientOcclusion, boolean gui3d, boolean builtInRenderer, TextureAtlasSprite particle) {
        this.ambientOcclusion = ambientOcclusion;
        this.gui3d = gui3d;
        this.builtInRenderer = builtInRenderer;
        this.particle = particle;
    }

    public ModelProperties(ModelProperties from) {
        this(from, from.particle);
    }

    public ModelProperties(ModelProperties from, TextureAtlasSprite particle) {
        this(from.isAmbientOcclusion(), from.isGui3d(), from.isBuiltInRenderer(), particle);
    }

    public static ModelProperties createFromModel(IBakedModel model) {
        return new ModelProperties(model.isAmbientOcclusion(), model.isGui3d(), model.isBuiltInRenderer(), model.getParticleTexture());
    }

    public boolean isAmbientOcclusion() { return ambientOcclusion; }
    public boolean isGui3d() { return gui3d; }
    public boolean isBuiltInRenderer() { return builtInRenderer; }

    public TextureAtlasSprite getParticleTexture() {
        return particle != null ? particle : Minecraft.getMinecraft().getTextureMapBlocks().getMissingSprite();
    }

    @Override
    public ModelProperties copy() { return new ModelProperties(this); }

    public static class PerspectiveProperties extends ModelProperties {
        public static final PerspectiveProperties DEFAULT_BLOCK = new PerspectiveProperties(ForgeBlockStateV1.Transforms.DEFAULT_BLOCK, true, true);
        public static final PerspectiveProperties DEFAULT_ITEM = new PerspectiveProperties(ForgeBlockStateV1.Transforms.DEFAULT_ITEM, true, false);

        private final IModelState modelState;

        public PerspectiveProperties(IModelState modelState, boolean ambientOcclusion, boolean gui3d) {
            this(modelState, ambientOcclusion, gui3d, false, null);
        }

        public PerspectiveProperties(IModelState modelState, boolean ambientOcclusion, boolean gui3d, boolean builtInRenderer, TextureAtlasSprite particle) {
            super(ambientOcclusion, gui3d, builtInRenderer, particle);
            this.modelState = modelState;
        }

        public PerspectiveProperties(IModelState modelState, ModelProperties from) {
            super(from);
            this.modelState = modelState;
        }

        public PerspectiveProperties(PerspectiveProperties from) {
            this(from.modelState, from);
        }

        public IModelState getModelState() { return modelState; }

        @Override
        public PerspectiveProperties copy() { return new PerspectiveProperties(this); }
    }
}
