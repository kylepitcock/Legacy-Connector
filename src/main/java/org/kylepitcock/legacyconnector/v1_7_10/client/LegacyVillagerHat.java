package org.kylepitcock.legacyconnector.v1_7_10.client;

import net.minecraft.client.model.VillagerModel;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.VillagerBridge;

/**
 * Villagers in a 1.7.10 profession skin drawn without the modern model's hat in the base pass. The 1.7.10 villager model had no hat, so the
 * skin's hat area is left transparent ({@link VillagerBridge}); the base villager texture under it may draw a hat there (Programmer Art's
 * is a green hood), which showed through. The profession layer shows the hat part again for its own pass, where the skin is transparent.
 */
public final class LegacyVillagerHat {
    private LegacyVillagerHat() {}

    public static void register(IEventBus bus) {
        bus.addListener(LegacyVillagerHat::onRender);
    }

    private static void onRender(RenderLivingEvent.Pre<?, ?> e) {
        if (!(e.getEntity() instanceof Villager villager) || !(e.getRenderer().getModel() instanceof VillagerModel<?> model)) return;
        if (!model.getHead().hasChild("hat")) return;
        // vanilla draws the base pass with the hat shown (the profession layer of the villager drawn before left it so)
        model.getHead().getChild("hat").visible = !VillagerBridge.wearsLegacySkin(villager.getVillagerData().getProfession());
    }
}
