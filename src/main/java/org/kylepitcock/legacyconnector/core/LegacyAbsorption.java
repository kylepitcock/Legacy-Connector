package org.kylepitcock.legacyconnector.core;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The legacy {@code setAbsorptionAmount}: it set any amount. The modern entity clamps it to its maximum absorption attribute, which is 0
 * until something raises it, so a mod's golden hearts never appeared. The attribute is raised by what the assigned amount needs.
 */
public final class LegacyAbsorption {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("legacyconnector", "legacy_absorption");

    private LegacyAbsorption() {}

    public static void set(LivingEntity living, float amount) {
        var attr = living.getAttribute(Attributes.MAX_ABSORPTION);
        if (attr != null) {
            var old = attr.getModifier(ID);
            double others = attr.getValue() - (old == null ? 0 : old.amount());
            double needed = Math.max(0, amount - others);
            if (old == null ? needed > 0 : needed != old.amount()) {
                attr.removeModifier(ID);
                if (needed > 0) attr.addPermanentModifier(new AttributeModifier(ID, needed, AttributeModifier.Operation.ADD_VALUE));
            }
        }
        living.setAbsorptionAmount(Math.max(0, amount));
    }
}
