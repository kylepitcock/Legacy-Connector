package org.kylepitcock.legacyconnector.compat.thermaldynamics;

import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.ItemBridge1122;

/** Contain the temporary empty duct stack while Connector probes a not-yet-initialized creative listing. */
public final class DuctSubtype1122 {
    private DuctSubtype1122() {}

    public static ItemStack copy(ItemStack source) {
        if (source.isEmpty() && ItemBridge1122.mcc$discoveringSubtypes()) return new ItemStack((Item) null);
        return source.copy();
    }
}
