package org.kylepitcock.legacyconnector.mixin.compat;

import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Galacticraft adds getItemStack(DataComponentHolder) to this interface and reflectively assumes every holder has
 * an itemStack field. Intercept that optional helper after it is merged, retaining wrappers that really expose the
 * field while returning EMPTY quietly for ordinary holders such as Hilt FluidStack.
 */
@Pseudo
@Mixin(value = DataComponentHolder.class, remap = false, priority = 500)
public interface DataComponentHolderGuardMixin {
    @Inject(method = "getItemStack", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    default void legacyconnector$quietlyResolveItemStack(DataComponentHolder holder,
            CallbackInfoReturnable<ItemStack> cir) {
        if (holder instanceof ItemStack stack) {
            cir.setReturnValue(stack);
            return;
        }
        try {
            var field = holder.getClass().getDeclaredField("itemStack");
            field.setAccessible(true);
            Object value = field.get(holder);
            cir.setReturnValue(value instanceof ItemStack stack ? stack : ItemStack.EMPTY);
        } catch (NoSuchFieldException | IllegalAccessException ignored) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }
}
