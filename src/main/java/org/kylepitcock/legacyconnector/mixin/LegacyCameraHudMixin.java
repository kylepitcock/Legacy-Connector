package org.kylepitcock.legacyconnector.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.player.Player;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps the local player's hotbar/HUD visible when a legacy mod switches {@code mc.getCameraEntity()} to a
 * stand-in {@code EntityPlayerSP} ({@code RemotePlayer}) whose own inventory is empty.
 */
@Mixin(Gui.class)
public abstract class LegacyCameraHudMixin {
    @Final
    @Shadow
    private Minecraft minecraft;

    @Inject(method = "getCameraPlayer", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$keepLocalPlayerHud(CallbackInfoReturnable<Player> cir) {
        if (cir.getReturnValue() instanceof RemotePlayer rp && minecraft.player != null
                && EntityBridge.wrap(rp) instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.EntityPlayerSP) {
            cir.setReturnValue(minecraft.player);
        }
    }
}
