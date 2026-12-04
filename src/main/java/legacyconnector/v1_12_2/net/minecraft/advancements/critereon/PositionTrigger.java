package legacyconnector.v1_12_2.net.minecraft.advancements.critereon;

import legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionTrigger;
import legacyconnector.v1_12_2.net.minecraft.advancements.PlayerAdvancements;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/**
 * Vanilla's location / slept_in_bed trigger. Mods fire it themselves; it fires the modern trigger, whose listeners are the modern advancements.
 * Listeners added here are not used.
 */
public class PositionTrigger implements ICriterionTrigger<PositionTrigger.Instance> {
    private final ResourceLocation id;

    public PositionTrigger(ResourceLocation id) {
        this.id = id;
    }

    @Override
    public ResourceLocation getId() {
        return id;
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
        return new Instance(id);
    }

    public void trigger(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP player) {
        var sp = player == null ? null : player.mcc$serverPlayer();
        if (sp == null) return;
        if ("slept_in_bed".equals(id.getPath())) net.minecraft.advancements.CriteriaTriggers.SLEPT_IN_BED.trigger(sp);
        else net.minecraft.advancements.CriteriaTriggers.LOCATION.trigger(sp);
    }

    public static class Instance extends AbstractCriterionInstance {
        public Instance(ResourceLocation criterion) {
            super(criterion);
        }
    }
}
