package org.kylepitcock.legacyconnector.mixin.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Preserve ZenUtils' discovery of CraftTweaker conversions after legacy Minecraft classes are relocated. */
@Pseudo
@Mixin(targets = "youyihj.zenutils.impl.zenscript.nat.CraftTweakerBridge", remap = false)
public abstract class ZenNativeWrapperCasterMixin {
    @Redirect(method = "refresh()V", at = @At(value = "INVOKE", target = "Ljava/lang/String;startsWith(Ljava/lang/String;)Z"),
            require = 0, remap = false)
    private boolean legacyconnector$includeRelocatedMinecraftTypes(String name, String prefix) {
        if (name.startsWith(prefix)) return true;
        if (!prefix.equals("net.minecraft")) return false;
        return name.startsWith("legacyconnector.v1_12_2.net.minecraft.")
                || name.startsWith("legacyconnector_synth.v1_12_2.net.minecraft.");
    }
}
