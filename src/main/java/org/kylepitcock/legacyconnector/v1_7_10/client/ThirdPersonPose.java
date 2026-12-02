package org.kylepitcock.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;

import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.RenderBlocks;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;

/**
 * 1.7.10's third-person item matrix, for {@code IItemRenderer}s drawing {@code EQUIPPED}: they are tuned to it, and from the
 * modern item display transform a held gun floated beside the hand, turned and sized wrongly (#338). The modern pose is
 * walked back to the arm bone ({@code ItemInHandLayer} and the item model's display transform undone), then placed as
 * {@code RenderPlayer.renderEquippedItems} and {@code ForgeHooksClient.renderEquippedItem} did.
 */
final class ThirdPersonPose {
    private ThirdPersonPose() {}

    static void apply(PoseStack pose, net.minecraft.world.item.ItemStack stack, Item item, boolean block3d, boolean equippedBlock) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        var applied = new PoseStack();
        // ItemInHandLayer, from the arm bone to the item
        applied.mulPose(Axis.XP.rotationDegrees(-90.0F));
        applied.mulPose(Axis.YP.rotationDegrees(180.0F));
        applied.translate(1 / 16.0F, 0.125F, -0.625F);
        // ItemRenderer: the model's display transform, then the model's corner
        mc.getItemRenderer().getModel(stack, mc.level, null, 0).applyTransform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, applied, false);
        applied.translate(-0.5F, -0.5F, -0.5F);
        pose.mulPose(new Matrix4f(applied.last().pose()).invert());

        // RenderPlayer.renderEquippedItems (RenderBiped placed mobs' items the same way)
        pose.translate(-0.0625F, 0.4375F, 0.0625F);
        if (block3d || isBlockIn3d(item)) {
            float s = 0.375F;
            pose.translate(0.0F, 0.1875F, -0.3125F);
            pose.mulPose(Axis.XP.rotationDegrees(20.0F));
            pose.mulPose(Axis.YP.rotationDegrees(45.0F));
            pose.scale(-s, -s, s);
        } else if (item.isFull3D()) {
            float s = 0.625F;
            if (item.shouldRotateAroundWhenRendering()) {
                pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
                pose.translate(0.0F, -0.125F, 0.0F);
            }
            pose.translate(0.0F, 0.1875F, 0.0F);
            pose.scale(s, -s, s);
            pose.mulPose(Axis.XP.rotationDegrees(-100.0F));
            pose.mulPose(Axis.YP.rotationDegrees(45.0F));
        } else {
            float s = 0.375F;
            pose.translate(0.25F, 0.1875F, -0.1875F);
            pose.scale(s, s, s);
            pose.mulPose(Axis.ZP.rotationDegrees(60.0F));
            pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(20.0F));
        }
        // ForgeHooksClient.renderEquippedItem
        if (equippedBlock) {
            pose.translate(-0.5F, -0.5F, -0.5F);
        } else {
            pose.translate(0.0F, -0.3F, 0.0F);
            pose.scale(1.5F, 1.5F, 1.5F);
            pose.mulPose(Axis.YP.rotationDegrees(50.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(335.0F));
            pose.translate(-0.9375F, -0.0625F, 0.0F);
        }
    }

    private static boolean isBlockIn3d(Item item) {
        if (!(item instanceof ItemBlock ib)) return false;
        Block block = ib.mcc$block();
        return block != null && RenderBlocks.renderItemIn3d(block.getRenderType());
    }
}
