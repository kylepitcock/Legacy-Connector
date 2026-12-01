package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/**
 * Curios 5.x's {@code ICurioRenderer.ModelRender} (Minecraft 1.20.1), which Curios 9.x (1.21.1) no longer has: a renderer that only names a model and
 * its texture, the interface does the drawing. A translated 1.20.1 mod's references to it (in bytecode or as a {@code Class.forName} string) are renamed
 * here ({@code forward/1.20.1/lib-classes.tsv}), and it extends 9.x's {@link ICurioRenderer}, so Curios registers and calls it like any renderer.
 * Same default behaviour as 5.x.
 */
public interface CuriosModelRender<L extends Model> extends ICurioRenderer {

    L getModel(ItemStack stack, SlotContext slotContext);

    ResourceLocation getModelTexture(ItemStack stack, SlotContext slotContext);

    default void renderModel(ItemStack stack, SlotContext slotContext, PoseStack poseStack,
            RenderLayerParent<LivingEntity, EntityModel<LivingEntity>> renderLayerParent, MultiBufferSource buffers, int light) {
        CuriosClientCompat.renderModel(getModel(stack, slotContext), getModelTexture(stack, slotContext), poseStack, buffers, light,
                stack.hasFoil() ? RenderType.entityGlint() : null);
    }

    default void prepareModel(ItemStack stack, SlotContext slotContext, PoseStack poseStack,
            RenderLayerParent<LivingEntity, EntityModel<LivingEntity>> renderLayerParent,
            float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    @SuppressWarnings("unchecked")
    default <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext slotContext, PoseStack poseStack,
            RenderLayerParent<T, M> renderLayerParent, MultiBufferSource buffers, int light,
            float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        RenderLayerParent<LivingEntity, EntityModel<LivingEntity>> parent = (RenderLayerParent<LivingEntity, EntityModel<LivingEntity>>) (Object) renderLayerParent;
        prepareModel(stack, slotContext, poseStack, parent, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
        renderModel(stack, slotContext, poseStack, parent, buffers, light);
    }
}
