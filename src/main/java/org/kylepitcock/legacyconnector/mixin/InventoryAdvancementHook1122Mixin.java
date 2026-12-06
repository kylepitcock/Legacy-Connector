package org.kylepitcock.legacyconnector.mixin;

import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Delivers native inventory changes to the original 1.12 advancement predicates. */
@Mixin(InventoryChangeTrigger.class)
public abstract class InventoryAdvancementHook1122Mixin {
    private static final java.util.concurrent.atomic.AtomicBoolean legacyconnector$reported = new java.util.concurrent.atomic.AtomicBoolean();

    @Inject(method = "trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"))
    private void legacyconnector$legacyInventory(ServerPlayer player, Inventory inventory, ItemStack stack, CallbackInfo ci) {
        try {
            legacyconnector.v1_12_2.net.minecraft.advancements.CriteriaTriggers.INVENTORY_CHANGED.mcc$nativeInventoryChanged(player, inventory);
        } catch (Throwable failure) {
            if (failure instanceof VirtualMachineError fatal) throw fatal;
            if (failure instanceof ThreadDeath fatal) throw fatal;
            if (legacyconnector$reported.compareAndSet(false, true))
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Advancements1122").warn("Legacy inventory advancement dispatch failed", failure);
        }
    }
}
