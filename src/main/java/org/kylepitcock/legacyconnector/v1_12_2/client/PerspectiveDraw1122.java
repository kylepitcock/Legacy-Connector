package org.kylepitcock.legacyconnector.v1_12_2.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.IBakedModel;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ItemCameraTransforms;

/**
 * Baked models that draw their item inside {@code handlePerspective} (MDXLib's item renderers: AVP's guns, tools, spawn
 * items and block items): 1.12 called it in the middle of {@code RenderItem}, with GL ready to draw. The game asks for the
 * transform where nothing can be drawn, so the item draw's buffers are noted around {@code ItemRenderer.render} and opened
 * as a legacy render frame for a mod's own perspective handler (#337).
 */
public final class PerspectiveDraw1122 {
    private record Draw(MultiBufferSource buffers, int light, int overlay) {}

    private static Draw current; // item drawing happens on the render thread only
    private static final ClassValue<Boolean> OWN_HANDLER = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                var declared = type.getMethod("handlePerspective", ItemCameraTransforms.TransformType.class).getDeclaringClass();
                return !declared.getName().startsWith("legacyconnector.") && !declared.getName().startsWith("org.kylepitcock.");
            } catch (NoSuchMethodException | RuntimeException | LinkageError e) {
                return false;
            }
        }
    };

    private PerspectiveDraw1122() {}

    /** Runs a modern item draw with its buffers known to perspective handlers. */
    public static void during(MultiBufferSource buffers, int light, int overlay, Runnable draw) {
        Draw outer = current;
        current = new Draw(buffers, light, overlay);
        try {
            draw.run();
        } finally {
            current = outer;
        }
    }

    /** Calls the model's perspective handler, inside a render frame on {@code pose} when it is the mod's own and an item is being drawn. */
    static <T> T perspective(IBakedModel legacy, PoseStack pose, java.util.function.Supplier<T> call) {
        Draw draw = current;
        if (draw == null || !com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread() || !OWN_HANDLER.get(legacy.getClass())) return call.get();
        RenderContext.beginItem(pose, draw.buffers, draw.light, draw.overlay);
        try {
            RenderContext.bindTexture(TextureAtlas.LOCATION_BLOCKS); // 1.12's RenderItem had the block atlas bound
            return call.get();
        } finally {
            RenderContext.endItem();
        }
    }
}
