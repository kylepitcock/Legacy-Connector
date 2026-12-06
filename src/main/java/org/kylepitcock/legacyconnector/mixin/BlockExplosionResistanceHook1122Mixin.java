package org.kylepitcock.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import org.kylepitcock.legacyconnector.mixinplugin.CoremodHook;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.CoremodSites1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Base block implementation only; block overrides remain responsible for their own behavior. */
@CoremodHook
@Mixin(IBlockExtension.class)
public interface BlockExplosionResistanceHook1122Mixin {
    @Inject(method = "getExplosionResistance", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$resistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion, CallbackInfoReturnable<Float> cir) {
        if (CoremodSites1122.BLOCK_RESISTANCE.listed()) cir.setReturnValue(CoremodSites1122.blockResistance(cir.getReturnValueF(), level, pos));
    }
}
