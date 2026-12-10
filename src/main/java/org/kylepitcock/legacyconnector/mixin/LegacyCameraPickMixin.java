package org.kylepitcock.legacyconnector.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents {@code GameRenderer.pick} from targeting {@code minecraft.player} when a separate stand-in camera entity
 * is active (otherwise a camera placed inside the seated player's bounding box hits the player themselves and causes
 * left-click attacks to send an invalid self-attack packet).
 */
@Mixin(GameRenderer.class)
public abstract class LegacyCameraPickMixin {
    @Final
    @Shadow
    private Minecraft minecraft;

    @Inject(method = "pick(F)V", at = @At("TAIL"), require = 0)
    private void legacyconnector$ignoreSelfPickUnderForeignCamera(float partialTicks, CallbackInfo ci) {
        if (minecraft.player == null || minecraft.getCameraEntity() == minecraft.player) return;
        if (minecraft.hitResult instanceof EntityHitResult ehr && ehr.getEntity() == minecraft.player) {
            minecraft.hitResult = BlockHitResult.miss(ehr.getLocation(), Direction.UP, BlockPos.containing(ehr.getLocation()));
            minecraft.crosshairPickEntity = null;
        }
    }
}
