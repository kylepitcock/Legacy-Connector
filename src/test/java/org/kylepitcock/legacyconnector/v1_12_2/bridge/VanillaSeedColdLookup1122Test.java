package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.item.ItemSeedFood;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class VanillaSeedColdLookup1122Test {
    @BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true); dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void modernFirstLookupUsesTheSameTypedLegacyPotato() {
        var fromStack = Stacks1122.fromModern(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.POTATO)).getItem();
        assertInstanceOf(ItemSeedFood.class, fromStack);
        assertSame(legacyconnector.v1_12_2.net.minecraft.init.Items.POTATO, fromStack);
        assertSame(fromStack, Vanilla1122.itemForModern(net.minecraft.world.item.Items.POTATO));
    }
}
