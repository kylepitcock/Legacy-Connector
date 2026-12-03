package org.kylepitcock.legacyconnector.v1_12_2.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.IBakedModel;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;

/**
 * Baked models that draw their item inside {@code handlePerspective} (MDXLib's item renderers: AVP's guns, tools, spawn
 * items and block items): 1.12 called it in the middle of {@code RenderItem}, with GL ready to draw. The game asks for the
 * transform where nothing can be drawn, so the item draw's buffers are noted around {@code ItemRenderer.render} and opened
 * as a legacy render frame for a mod's own perspective handler (#337).
 *
 * <p>The same holds for a model's {@code getQuads}: 1.12 asked it for an item's quads in the middle of {@code RenderItem},
 * and some models draw the item right there and return no quads (iChunUtil's {@code ModelBaseWrapper}: PortalGun's guns
 * were invisible, #397). The quad queries of a mod's own item model therefore run inside a render frame too.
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

    private static final ClassValue<Boolean> OWN_QUADS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                var declared = type.getMethod("getQuads", IBlockState.class, EnumFacing.class, long.class).getDeclaringClass();
                return !declared.getName().startsWith("legacyconnector.") && !declared.getName().startsWith("org.kylepitcock.");
            } catch (NoSuchMethodException | RuntimeException | LinkageError e) {
                return false;
            }
        }
    };

    private PerspectiveDraw1122() {}

    /** Runs the modern loop over a legacy model's item quads, inside a render frame on {@code pose} when the quads come from the mod's own code. */
    public static void quads(Models1122.ModernView view, PoseStack pose, Runnable loop) {
        Draw draw = current;
        if (draw == null || !com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread() || !OWN_QUADS.get(view.mcc$legacy().getClass())) {
            loop.run();
            return;
        }
        RenderContext.beginItem(pose, draw.buffers, draw.light, draw.overlay);
        try {
            RenderContext.bindTexture(TextureAtlas.LOCATION_BLOCKS);
            loop.run();
        } finally {
            // a draw the model began and never finished must not make the next one fail with "Already building!"
            legacyconnector.v1_12_2.net.minecraft.client.renderer.Tessellator.mcc$reset();
            RenderContext.endItem();
        }
    }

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
