package org.kylepitcock.legacyconnector.mixin;

import legacyconnector.v1_20_1.Caps1201;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The providers mods attach to this object live in it, and are freed with it (see {@link Caps1201.Holder1201}). */
@Mixin(ItemStack.class)
public abstract class ItemStackForgeCapsMixin implements Caps1201.Holder1201 {
    @Unique
    private Object legacyconnector$caps;

    @Override
    public Object legacyconnector$caps() {
        return legacyconnector$caps;
    }

    @Override
    public void legacyconnector$caps(Object caps) {
        legacyconnector$caps = caps;
    }
}
