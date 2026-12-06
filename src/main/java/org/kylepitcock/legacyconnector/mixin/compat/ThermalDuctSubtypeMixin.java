package org.kylepitcock.legacyconnector.mixin.compat;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import org.kylepitcock.legacyconnector.compat.thermaldynamics.DuctSubtype1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Prevent a premature registration probe from adding NBT to the shared empty stack. */
@Pseudo
@Mixin(targets = "cofh.thermaldynamics.duct.DuctItem", remap = false)
public abstract class ThermalDuctSubtypeMixin {
    @Redirect(method = {"getDenseItemStack", "getVacuumItemStack"},
            at = @At(value = "INVOKE", target = "Llegacyconnector/v1_12_2/net/minecraft/item/ItemStack;copy()Llegacyconnector/v1_12_2/net/minecraft/item/ItemStack;"),
            require = 0, remap = false)
    private ItemStack legacyconnector$copyForSubtypeProbe(ItemStack stack) {
        return DuctSubtype1122.copy(stack);
    }
}
