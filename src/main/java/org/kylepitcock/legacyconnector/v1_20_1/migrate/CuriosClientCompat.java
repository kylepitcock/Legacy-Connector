package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Client half of the Curios 5.x (1.20.1) API on Curios 9.x: helpers of the renderer interfaces 9.x dropped ({@link CuriosModelRender}). */
public final class CuriosClientCompat {
    private CuriosClientCompat() {
    }

    /** 5.x's static {@code ICurioRenderer.renderModel}: the model in its texture's render type, with the glint type over it when given. */
    public static void renderModel(Model model, ResourceLocation texture, PoseStack poseStack, MultiBufferSource buffers, int light, RenderType glint) {
        if (model == null || texture == null) return;
        RenderType type = model.renderType(texture);
        VertexConsumer consumer = glint != null ? VertexMultiConsumer.create(buffers.getBuffer(glint), buffers.getBuffer(type)) : buffers.getBuffer(type);
        model.renderToBuffer(poseStack, consumer, light, OverlayTexture.NO_OVERLAY, -1);
    }
}
