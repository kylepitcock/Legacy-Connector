package org.kylepitcock.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.kylepitcock.legacyconnector.v1_12_2.client.PerspectiveDraw1122;
import org.spongepowered.asm.mixin.Mixin;

/** Notes the buffers of the item being drawn for 1.12.2 models that draw inside {@code handlePerspective} or {@code getQuads} (see {@link PerspectiveDraw1122}). */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererPerspectiveDrawMixin1122 {
    @WrapMethod(method = "render", require = 0)
    private void legacyconnector$perspectiveDraw(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay, BakedModel model, Operation<Void> original) {
        if (model instanceof org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.ModernView) {
            PerspectiveDraw1122.during(buffers, light, overlay,
                    () -> original.call(stack, context, leftHand, pose, buffers, light, overlay, model));
        } else {
            original.call(stack, context, leftHand, pose, buffers, light, overlay, model);
        }
    }

    @WrapMethod(method = "renderModelLists", require = 0)
    private void legacyconnector$drawingQuads(BakedModel model, ItemStack stack, int light, int overlay, PoseStack pose, VertexConsumer buffer,
            Operation<Void> original) {
        if (model instanceof org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.ModernView view) {
            PerspectiveDraw1122.quads(view, pose, () -> original.call(model, stack, light, overlay, pose, buffer));
        } else {
            original.call(model, stack, light, overlay, pose, buffer);
        }
    }
}
