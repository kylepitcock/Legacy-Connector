package org.kylepitcock.legacyconnector.mixin;

import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 1.7.10 lit a face from the neighbouring block only when the render bounds reached that side of the cell. Smooth lighting also does
 * so for any face of a block whose collision shape is full, and a legacy block whose bounds follow its tile entity (IC2's cables) answers
 * a full cube there when asked without a world: the inset sides next to a solid block were black.
 */
@Mixin(ModelBlockRenderer.class)
public class LegacyInsetFaceLightMixin {
    @Redirect(method = "calculateShape", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isCollisionShapeFullBlock(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean legacyconnector$insetFacesUseOwnLight(BlockState state, BlockGetter level, BlockPos pos) {
        return !(state.getBlock() instanceof LegacyBlockAdapter) && state.isCollisionShapeFullBlock(level, pos);
    }
}
