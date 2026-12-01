package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;

/**
 * Curios 5.x's {@code ICurioRenderer.HumanoidRender} (Minecraft 1.20.1), gone in Curios 9.x: a humanoid model (a hat, armour-like piece) posed like the
 * wearer's own model each frame and drawn with the armour glint. See {@link CuriosModelRender}.
 */
public interface CuriosHumanoidRender extends CuriosModelRender<HumanoidModel<LivingEntity>> {

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    default void prepareModel(ItemStack stack, SlotContext slotContext, PoseStack poseStack,
            RenderLayerParent<LivingEntity, EntityModel<LivingEntity>> renderLayerParent,
            float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        HumanoidModel<LivingEntity> model = getModel(stack, slotContext);
        if (model == null) return;
        LivingEntity entity = slotContext.entity();
        EntityModel<LivingEntity> parent = renderLayerParent.getModel();
        if (parent instanceof HumanoidModel humanoid) humanoid.copyPropertiesTo(model);
        else parent.copyPropertiesTo(model);
        model.prepareMobModel(entity, limbSwing, limbSwingAmount, partialTicks);
        model.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
    }

    @Override
    default void renderModel(ItemStack stack, SlotContext slotContext, PoseStack poseStack,
            RenderLayerParent<LivingEntity, EntityModel<LivingEntity>> renderLayerParent, MultiBufferSource buffers, int light) {
        CuriosClientCompat.renderModel(getModel(stack, slotContext), getModelTexture(stack, slotContext), poseStack, buffers, light,
                stack.hasFoil() ? RenderType.armorEntityGlint() : null);
    }
}
