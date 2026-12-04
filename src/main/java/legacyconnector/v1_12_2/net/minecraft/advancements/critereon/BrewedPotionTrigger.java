package legacyconnector.v1_12_2.net.minecraft.advancements.critereon;

import legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionTrigger;
import legacyconnector.v1_12_2.net.minecraft.advancements.PlayerAdvancements;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/**
 * Vanilla's brewed_potion trigger. Mods fire it themselves; it fires the modern trigger, whose listeners are the modern advancements.
 * Listeners added here are not used.
 */
public class BrewedPotionTrigger implements ICriterionTrigger<BrewedPotionTrigger.Instance> {
    private static final ResourceLocation ID = new ResourceLocation("brewed_potion");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void addListener(PlayerAdvancements playerAdvancementsIn, ICriterionTrigger.Listener<Instance> listener) {
    }

    @Override
    public void removeListener(PlayerAdvancements playerAdvancementsIn, ICriterionTrigger.Listener<Instance> listener) {
    }

    @Override
    public void removeAllListeners(PlayerAdvancements playerAdvancementsIn) {
    }

    @Override
    public Instance deserializeInstance(com.google.gson.JsonObject json, com.google.gson.JsonDeserializationContext context) {
        return new Instance();
    }

    public void trigger(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP player, legacyconnector.v1_12_2.net.minecraft.potion.PotionType potion) {
        var sp = player == null ? null : player.mcc$serverPlayer();
        if (sp == null) return;
        if (potion == null || potion.getRegistryName() == null) return;
        net.minecraft.core.registries.BuiltInRegistries.POTION.getHolder(potion.getRegistryName().mcc$modern()).ifPresent(p -> net.minecraft.advancements.CriteriaTriggers.BREWED_POTION.trigger(sp, p));
    }

    public static class Instance extends AbstractCriterionInstance {
        public Instance() {
            super(ID);
        }
    }
}
