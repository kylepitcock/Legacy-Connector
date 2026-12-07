package org.kylepitcock.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.vertex.PoseStack;
import legacyconnector.v1_7_10.net.minecraft.client.model.ModelBiped;
import legacyconnector.v1_7_10.net.minecraft.item.ItemArmor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyItemAdapter;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge;
import org.slf4j.LoggerFactory;

/**
 * Draws legacy armor: 1.7.10 armor is a texture on a ModelBiped (the item's own {@code getArmorModel} when it has one), which modern
 * armor rendering knows nothing about because legacy armor items are not modern armor items.
 */
public class LegacyArmorLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PREFIX = {"leather", "chainmail", "iron", "diamond", "gold"};
    private static ModelBiped outer;
    private static ModelBiped inner;
    private static int failures;

    public LegacyArmorLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    /**
     * 1.7.10 skins had no outer layer, so legacy armor was made to cover only the body: where a player wears it, the skin's
     * outer layer (hat, jacket and sleeves, trousers) is hidden instead of poking through it (Fisk's Heroes' suits).
     */
    public static void registerOverlayHiding() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre e) -> {
            var player = e.getEntity();
            var model = e.getRenderer().getModel();
            if (legacyArmor(player, EquipmentSlot.HEAD)) model.hat.visible = false;
            if (legacyArmor(player, EquipmentSlot.CHEST)) {
                model.jacket.visible = false;
                model.leftSleeve.visible = false;
                model.rightSleeve.visible = false;
            }
            if (legacyArmor(player, EquipmentSlot.LEGS)) {
                model.leftPants.visible = false;
                model.rightPants.visible = false;
            }
        });
    }

    static boolean legacyArmor(LivingEntity entity, EquipmentSlot slot) {
        var stack = entity.getItemBySlot(slot);
        return !stack.isEmpty() && stack.getItem() instanceof LegacyItemAdapter adapter && adapter.legacyItem() instanceof ItemArmor;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
            float netHeadYaw, float headPitch) {
        if (failures > 20) return;
        for (int slot = 0; slot < 4; slot++) {
            var stack = entity.getItemBySlot(SLOTS[slot]);
            if (stack.isEmpty() || !(stack.getItem() instanceof LegacyItemAdapter adapter) || !(adapter.legacyItem() instanceof ItemArmor armor) || armor.armorType != slot) continue;
            if (!ClientEvents1710.armorPiece(entity, slot, stack, partialTick)) continue;
            RenderContext.beginWorld(pose, buffers, light, LivingEntityRenderer.getOverlayCoords(entity, 0.0F));
            try {
                var legacyEntity = EntityBridge.wrap(entity);
                var legacyStack = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
                ModelBiped model = armor.getArmorModel((legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase) legacyEntity, legacyStack, slot);
                if (model == null) {
                    if (outer == null) {
                        outer = new ModelBiped(1.0F);
                        inner = new ModelBiped(0.5F);
                    }
                    model = slot == 2 ? inner : outer;
                    // 1.7.10's RenderPlayer picked the parts per slot on the vanilla model only, before ForgeHooksClient.getArmorModel: a model the
                    // item supplies keeps the visibility it set itself (Fisk's suit model draws the whole body from the chest piece)
                    model.bipedHead.showModel = slot == 0;
                    model.bipedHeadwear.showModel = slot == 0;
                    model.bipedBody.showModel = slot == 1 || slot == 2;
                    model.bipedRightArm.showModel = slot == 1;
                    model.bipedLeftArm.showModel = slot == 1;
                    model.bipedRightLeg.showModel = slot == 2 || slot == 3;
                    model.bipedLeftLeg.showModel = slot == 2 || slot == 3;
                }
                String path = armor.getArmorTexture(legacyStack, legacyEntity, slot, null);
                ResourceLocation texture = path != null ? textureOf(path) : defaultTexture(armor, slot, "");
                model.isSneak = entity.isCrouching();
                model.isRiding = entity.isPassenger();
                model.isChild = entity.isBaby();
                model.onGround = entity.getAttackAnim(partialTick);
                model.heldItemRight = entity.getMainHandItem().isEmpty() ? 0 : 1;
                RenderContext.bindTexture(texture);
                RenderContext.setArmorLayering(true);
                // 1.7.10 tinted dyeable armor (leather, and a mod's own: any item whose getColor answers) and drew its overlay on top.
                // An item that answers the same texture for the overlay pass (IC2's quantum suit) painted over the tint with it
                int color = armor.getColor(legacyStack);
                ResourceLocation top = null;
                if (color != -1) {
                    String overlay = armor.getArmorTexture(legacyStack, legacyEntity, slot, "overlay");
                    top = overlay != null ? textureOf(overlay) : defaultTexture(armor, slot, "_overlay");
                    if (!top.equals(texture)) RenderContext.color((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, 1.0F);
                }
                model.render(legacyEntity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, 0.0625F);
                if (top != null && !top.equals(texture) && exists(top)) {
                    RenderContext.bindTexture(top);
                    RenderContext.color(1.0F, 1.0F, 1.0F, 1.0F);
                    model.render(legacyEntity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, 0.0625F);
                }
            } catch (RuntimeException | LinkageError e) {
                if (failures++ < 3) LoggerFactory.getLogger("LegacyConnector/Render").error("Legacy armor {} failed to render", armor.getClass().getName(), e);
            } finally {
                RenderContext.setArmorLayering(false);
                RenderContext.end();
            }
        }
    }

    /**
     * True when the entity wears legacy armor on its head: {@code CustomHeadLayerLegacyArmorMixin} then skips the vanilla head layer, which
     * would draw the non-armor item as a floating 3D item on top of the armor this layer draws.
     */
    public static boolean drawsHead(LivingEntity entity) {
        var item = entity.getItemBySlot(EquipmentSlot.HEAD).getItem();
        if (item instanceof LegacyItemAdapter a && a.legacyItem() instanceof ItemArmor) return true;
        // 1.12.2: LayerCustomHead skipped an ItemArmor of the head slot too (Thaumcraft's goggles and crimson hoods floated as items on the head)
        return item instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Item l
                && l.legacy() instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemArmor armor
                && armor.armorType == legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.HEAD;
    }

    private static ResourceLocation defaultTexture(ItemArmor armor, int slot, String suffix) {
        String prefix = armor.renderIndex >= 0 && armor.renderIndex < PREFIX.length ? PREFIX[armor.renderIndex] : "iron";
        return ResourceLocation.withDefaultNamespace("textures/models/armor/" + prefix + "_layer_" + (slot == 2 ? 2 : 1) + suffix + ".png");
    }

    private static boolean exists(ResourceLocation texture) {
        return net.minecraft.client.Minecraft.getInstance().getResourceManager().getResource(texture).isPresent();
    }

    private static ResourceLocation textureOf(String path) {
        int colon = path.indexOf(':');
        return colon < 0 ? TextureLocations.modern("minecraft", path) : TextureLocations.modern(path.substring(0, colon), path.substring(colon + 1));
    }
}
