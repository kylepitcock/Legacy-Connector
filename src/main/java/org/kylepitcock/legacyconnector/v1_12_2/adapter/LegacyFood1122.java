package org.kylepitcock.legacyconnector.v1_12_2.adapter;

import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemFood;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;

/** Resolve legacy food values against the actual stack after mods have initialized. */
final class LegacyFood1122 {
    private static final java.util.Set<Class<?>> REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Food1122");

    private LegacyFood1122() {}

    static FoodProperties properties(Item item, ItemStack stack) {
        FoodProperties base = stack.get(DataComponents.FOOD);
        // Explicit per-stack component changes belong to the host or another mod.
        if (base == null || !(item instanceof ItemFood food) || stack.getComponentsPatch().get(DataComponents.FOOD) != null) return base;
        try {
            var view = Stacks1122.fromModern(stack);
            int nutrition = food.getHealAmount(view);
            float modifier = food.getSaturationModifier(view);
            return new FoodProperties(nutrition, FoodConstants.saturationByModifier(nutrition, modifier), base.canAlwaysEat(),
                    base.eatSeconds(), base.usingConvertsTo(), base.effects());
        } catch (RuntimeException | LinkageError e) {
            if (REPORTED.add(item.getClass())) LOG.warn("Could not read runtime food values of {}; using constructor defaults: {}", item.getRegistryName(), e.toString());
            return base;
        }
    }
}
