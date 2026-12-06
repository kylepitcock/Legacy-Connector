package org.kylepitcock.legacyconnector.mixin.compat;

import java.util.function.Supplier;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Better P2P 1.5.x looks up third-party tunnel classes even in packs without their providers. */
@Pseudo
@Mixin(targets = "dev.lasm.betterp2p.CommonProxy", remap = false)
public abstract class BetterP2POptionalTunnelMixin {
    @Inject(method = "registerModTunnel(Ljava/util/function/Supplier;ILjava/lang/String;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$requireTunnelProvider(Supplier<?> item, int index, String tunnelClass,
                                                       CallbackInfo callback) {
        String provider = switch (tunnelClass) {
            case "me.ramidzkh.mekae2.ae2.ChemicalP2PTunnelPart" -> "appmek";
            case "stone.mae2.parts.p2p.PatternP2PTunnelPart", "stone.mae2.parts.p2p.EUP2PTunnelPart" -> "mae2";
            default -> null;
        };
        if (provider != null && !ModList.get().isLoaded(provider)) {
            callback.cancel();
        }
    }
}
