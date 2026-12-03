package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.common.ForgeModContainer;
import org.junit.jupiter.api.Test;

class UniversalBucketRegistry1122Test {
    @Test
    void forgeBucketIsEnumeratedByLegacyRegistryAndTaggedStackConverts() throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        ResourceLocation id = new ResourceLocation("forge:bucketfilled");
        var flag = legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry.class.getDeclaredField("universalBucket");
        flag.setAccessible(true);
        boolean wasEnabled = flag.getBoolean(null);
        var previous = Registries1122.ITEMS.remove(id);
        try {
            flag.setBoolean(null, false);
            Registries1122.registerForgeBucket();
            assertFalse(Item.REGISTRY.getKeys().contains(id));
            legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry.enableUniversalBucket();
            Registries1122.registerForgeBucket();
            var bucket = ForgeModContainer.mcc$get$universalBucket(null);
            assertTrue(Item.REGISTRY.getKeys().contains(id));
            assertSame(bucket, Item.REGISTRY.getObject(id));
            assertTrue(Registries1122.ITEMS.getValues().contains(bucket));
            var stack = new ItemStack(bucket);
            var nbt = new NBTTagCompound();
            nbt.setString("FluidName", "water");
            nbt.setInteger("Amount", 1000);
            stack.setTagCompound(nbt);
            assertSame(net.minecraft.world.item.Items.WATER_BUCKET, Stacks1122.toModern(stack).getItem());
        } finally {
            Registries1122.ITEMS.remove(id);
            if (previous != null) Registries1122.ITEMS.registerVanilla(previous);
            flag.setBoolean(null, wasEnabled);
        }
    }
}
