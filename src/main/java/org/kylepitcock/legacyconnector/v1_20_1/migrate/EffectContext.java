package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;

/**
 * The entity whose effect is being added or removed. 1.20.1 {@code MobEffect.addAttributeModifiers/removeAttributeModifiers} were given it (mods, MCreator
 * ones above all, hang "effect started" and "effect expired" code on these two overrides); 1.21.1 passes the attribute map alone. The mixin on
 * {@code LivingEntity} keeps the entity here around the two calls and the loader's bridges hand it to the old overrides.
 */
public final class EffectContext {
    private EffectContext() {}

    private record Current(LivingEntity entity, int amplifier) {}

    private static final ThreadLocal<Current> CURRENT = new ThreadLocal<>();

    /** Sets the entity; returns what to hand to {@link #pop} afterwards. */
    public static Object push(LivingEntity entity, int amplifier) {
        Current previous = CURRENT.get();
        CURRENT.set(new Current(entity, amplifier));
        return previous;
    }

    public static void pop(Object previous) {
        CURRENT.set((Current) previous);
    }

    /** The entity of the running add or remove, or null when something else calls the method. */
    public static LivingEntity entity(AttributeMap attributes) {
        Current c = CURRENT.get();
        return c == null ? null : c.entity();
    }

    public static int amplifier(AttributeMap attributes) {
        Current c = CURRENT.get();
        return c == null ? 0 : c.amplifier();
    }
}
