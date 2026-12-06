package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.function.Consumer;
import legacyconnector.v1_12_2.net.minecraftforge.event.RegistryEvent;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Event;

/** Posts the registry events of the registries typed at runtime. */
public final class Registries1122R {
    private Registries1122R() {}

    /** The vanilla potion types as entries of the registry (idempotent); the event of the registry still goes out later. */
    public static void registerVanillaPotionTypes() {
        Registries1122.POTION_TYPES.mcc$type("net.minecraft.potion.PotionType");
        Vanilla1122.registerPotionTypes(Registries1122.POTION_TYPES.getRegistrySuperType());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void postSynthesized(Consumer<Event> post) {
        Registries1122.POTION_TYPES.mcc$type("net.minecraft.potion.PotionType");
        // the vanilla effects and enchantments become registry entries when their constant classes load
        for (String c : new String[] {"legacyconnector.v1_12_2.net.minecraft.init.MobEffects", "legacyconnector.v1_12_2.net.minecraft.init.Enchantments"}) {
            try {
                Class.forName(c, true, Registries1122R.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                // the constants stay unregistered
            }
        }
        Vanilla1122.registerPotionTypes(Registries1122.POTION_TYPES.getRegistrySuperType());
        Registries1122.VILLAGER_PROFESSIONS.mcc$type("net.minecraftforge.fml.common.registry.VillagerRegistry$VillagerProfession");
        // the vanilla professions and careers, so handlers of the event and later code find them by name
        legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.VillagerRegistry.mcc$registerVanilla();
        for (Registries1122.Reg reg : new Registries1122.Reg[] {Registries1122.POTION_TYPES, Registries1122.VILLAGER_PROFESSIONS}) {
            if (reg.getRegistrySuperType() == null) continue;
            post.accept(new RegistryEvent.Register(reg));
        }
    }

    /** Populate the 1.12 sound registry in its original order before taking the VANILLA stage. */
    public static void initializeVanillaSoundEvents() {
        for (String field : VanillaSoundIds1122.IDS.keySet()) {
            try {
                var sound = (legacyconnector.v1_12_2.net.minecraft.util.SoundEvent)
                        legacyconnector.v1_12_2.net.minecraft.init.SoundEvents.class.getField(field).get(null);
                Registries1122.SOUND_EVENTS.registerVanilla(sound);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("missing 1.12 sound constant " + field, e);
            }
        }
    }
}
