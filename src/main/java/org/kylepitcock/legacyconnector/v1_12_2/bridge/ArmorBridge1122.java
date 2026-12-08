package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemArmor;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.DamageSource;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;
import legacyconnector.v1_12_2.net.minecraftforge.common.ISpecialArmor;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Item;
import org.slf4j.LoggerFactory;

/**
 * What 1.12.2 and Forge did with worn mod armor and the modern game does not: {@code Item.onArmorTick} every player tick (jetpacks, night
 * vision, hazmat suits, quantum armor), {@code ISpecialArmor}'s own damage absorption, and durability loss of armor that is not a modern
 * {@code ArmorItem}.
 */
public final class ArmorBridge1122 {
    /** Forge's armor inventory order: 0 boots .. 3 helmet. */
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    private static int failures;

    private ArmorBridge1122() {}

    static void register(IEventBus bus) {
        bus.addListener((PlayerTickEvent.Post e) -> tick(e.getEntity()));
        bus.addListener((LivingIncomingDamageEvent e) -> {
            var entity = e.getEntity();
            for (var slot : SLOTS) {
                if (legacy(entity, slot) instanceof ISpecialArmor) {
                    var source = e.getSource();
                    e.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> absorb(entity, source, container, reduction));
                    return;
                }
            }
        });
        bus.addListener((LivingDamageEvent.Post e) -> wear(e));
    }

    private static Item legacy(LivingEntity entity, EquipmentSlot slot) {
        var stack = entity.getItemBySlot(slot);
        return !stack.isEmpty() && stack.getItem() instanceof Legacy1122Item i ? i.legacy() : null;
    }

    private static void failed(String what, Throwable e) {
        if (failures++ < 5 || failures % 2000 == 0) LoggerFactory.getLogger("LegacyConnector/Events").error("1.12.2 {} failed ({} so far)", what, failures, e);
    }

    private static void tick(net.minecraft.world.entity.player.Player player) {
        EntityPlayer view = null;
        for (var slot : SLOTS) {
            Item item = legacy(player, slot);
            if (item == null) continue;
            try {
                if (view == null) view = EventBridge1122.player(player);
                if (view == null) return;
                item.onArmorTick(WorldBridge1122.wrap(player.level()), view, Stacks1122.view(player.getItemBySlot(slot)));
            } catch (RuntimeException | LinkageError e) {
                failed("onArmorTick of " + item.getClass().getName(), e);
            }
        }
        if (view != null) Stacks1122.flushViews();
    }

    private static float absorb(LivingEntity entity, net.minecraft.world.damagesource.DamageSource source, DamageContainer container, float reduction) {
        float before = container.getNewDamage();
        if (before <= 0.0F) return reduction;
        try {
            if (!(EntityBridge1122.wrap(entity) instanceof EntityLivingBase victim)) return reduction;
            NonNullList<ItemStack> worn = NonNullList.withSize(4, ItemStack.EMPTY);
            for (int i = 0; i < SLOTS.length; i++) {
                if (legacy(entity, SLOTS[i]) instanceof ISpecialArmor) worn.set(i, Stacks1122.view(entity.getItemBySlot(SLOTS[i])));
            }
            float left = ISpecialArmor.ArmorProperties.applyArmor(victim, worn, DamageSource.mcc$of(source), before);
            Stacks1122.flushViews();
            if (left >= before) return reduction;
            if (left <= 0.0F) return before;
            container.setNewDamage(left);
            return reduction * (left / before);
        } catch (RuntimeException | LinkageError e) {
            failed("ISpecialArmor", e);
            return reduction;
        }
    }

    /** Every worn {@code ItemArmor} of a player loses max(1, damage / 4) durability for a hit armor counts against. */
    private static void wear(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof net.minecraft.world.entity.player.Player player) || player.level().isClientSide()) return;
        if (e.getSource().is(DamageTypeTags.BYPASSES_ARMOR) || e.getOriginalDamage() <= 0.0F) return;
        int amount = Math.max(1, (int) (e.getOriginalDamage() / 4.0F));
        for (var slot : SLOTS) {
            Item item = legacy(player, slot);
            var stack = player.getItemBySlot(slot);
            if (item instanceof ItemArmor && !(item instanceof ISpecialArmor) && stack.isDamageableItem()) stack.hurtAndBreak(amount, player, slot);
        }
    }
}
