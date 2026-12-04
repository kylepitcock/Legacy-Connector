package org.kylepitcock.legacyconnector.v1_7_10.client;

import legacyconnector.v1_7_10.net.minecraft.client.model.ModelBiped;
import legacyconnector.v1_7_10.net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.CoremodSites;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge;
import org.slf4j.LoggerFactory;

/**
 * 1.7.10 posed the player and the armor over it with the same {@code ModelBiped.setRotationAngles}, so a pose a mod patched
 * into that method (flying, aiming) moved both. Here the armor is a legacy model and the player a modern one: the legacy pose
 * is computed once with and once without the patched hooks, and the parts the hooks moved are given to the player's model
 * too. The parts they leave alone keep the game's pose.
 */
public final class LegacyPlayerPose {
    private static final float EPSILON = 1.0E-4F;
    private static ModelBiped hooked;
    private static ModelBiped plain;
    private static ModelBiped fresh;
    private static int failures;

    private LegacyPlayerPose() {}

    public static void apply(Player player, PlayerModel<?> body, float swing, float amount, float age, float yaw, float pitch) {
        if (failures > 20 || !wanted(player)) return;
        try {
            if (hooked == null) {
                hooked = new ModelBiped(0.0F);
                plain = new ModelBiped(0.0F);
                fresh = new ModelBiped(0.0F);
            }
            var legacy = EntityBridge.wrap(player);
            for (ModelBiped m : new ModelBiped[] {hooked, plain}) {
                m.isSneak = player.isCrouching();
                m.isRiding = player.isPassenger();
                m.isChild = false;
                m.onGround = body.attackTime;
                m.heldItemRight = player.getMainHandItem().isEmpty() ? 0 : 1;
                m.heldItemLeft = player.getOffhandItem().isEmpty() ? 0 : 1;
            }
            // both start from the same state: a hook may move a part the vanilla pose never resets
            reset(hooked, plain);
            hooked.setRotationAngles(swing, amount, age, yaw, pitch, 0.0625F, legacy);
            // and what a coremod does in render() once the pose is set (Advanced Lightsabers' two-handed grip)
            if (CoremodSites.Client.RENDER_POSED.active()) CoremodSites.Client.RENDER_POSED.fire(hooked, legacy, swing, amount, age, yaw, pitch, 0.0625F);
            plain.mcc$poseWithoutHooks(swing, amount, age, yaw, pitch, 0.0625F, legacy);
            boolean moved = copy(hooked.bipedHead, plain.bipedHead, body.head);
            moved |= copy(hooked.bipedBody, plain.bipedBody, body.body);
            moved |= copy(hooked.bipedRightArm, plain.bipedRightArm, body.rightArm);
            moved |= copy(hooked.bipedLeftArm, plain.bipedLeftArm, body.leftArm);
            moved |= copy(hooked.bipedRightLeg, plain.bipedRightLeg, body.rightLeg);
            moved |= copy(hooked.bipedLeftLeg, plain.bipedLeftLeg, body.leftLeg);
            if (moved) {
                body.hat.copyFrom(body.head);
                body.jacket.copyFrom(body.body);
                body.rightSleeve.copyFrom(body.rightArm);
                body.leftSleeve.copyFrom(body.leftArm);
                body.rightPants.copyFrom(body.rightLeg);
                body.leftPants.copyFrom(body.leftLeg);
            }
        } catch (RuntimeException | LinkageError e) {
            if (failures++ < 3) LoggerFactory.getLogger("LegacyConnector/Render").warn("Legacy pose of the player model failed", e);
        }
    }

    /** A coremod patched the pose method, or the player wears legacy armor (whose mod may animate its wearer). */
    private static boolean wanted(Player player) {
        if (CoremodSites.Client.ANGLES_PRE.listed() || CoremodSites.Client.ANGLES_POST.listed() || CoremodSites.Client.RENDER_POSED.listed()) return true;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (LegacyArmorLayer.legacyArmor(player, slot)) return true;
        }
        return false;
    }

    private static void reset(ModelBiped a, ModelBiped b) {
        for (ModelBiped m : new ModelBiped[] {a, b}) {
            set(m.bipedHead, fresh.bipedHead);
            set(m.bipedBody, fresh.bipedBody);
            set(m.bipedRightArm, fresh.bipedRightArm);
            set(m.bipedLeftArm, fresh.bipedLeftArm);
            set(m.bipedRightLeg, fresh.bipedRightLeg);
            set(m.bipedLeftLeg, fresh.bipedLeftLeg);
        }
    }

    private static void set(ModelRenderer part, ModelRenderer from) {
        part.rotateAngleX = from.rotateAngleX;
        part.rotateAngleY = from.rotateAngleY;
        part.rotateAngleZ = from.rotateAngleZ;
        part.rotationPointX = from.rotationPointX;
        part.rotationPointY = from.rotationPointY;
        part.rotationPointZ = from.rotationPointZ;
    }

    private static boolean copy(ModelRenderer hooked, ModelRenderer plain, ModelPart out) {
        boolean turned = differs(hooked.rotateAngleX, plain.rotateAngleX) || differs(hooked.rotateAngleY, plain.rotateAngleY)
                || differs(hooked.rotateAngleZ, plain.rotateAngleZ);
        boolean shifted = differs(hooked.rotationPointX, plain.rotationPointX) || differs(hooked.rotationPointY, plain.rotationPointY)
                || differs(hooked.rotationPointZ, plain.rotationPointZ);
        if (turned) {
            out.xRot = hooked.rotateAngleX;
            out.yRot = hooked.rotateAngleY;
            out.zRot = hooked.rotateAngleZ;
        }
        if (shifted) {
            out.x = hooked.rotationPointX;
            out.y = hooked.rotationPointY;
            out.z = hooked.rotationPointZ;
        }
        return turned || shifted;
    }

    private static boolean differs(float a, float b) {
        return Math.abs(a - b) > EPSILON;
    }
}
