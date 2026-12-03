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
    void forgeBucketIsEnumeratedByLegacyRegistryAndTaggedStackConverts() {
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        Registries1122.registerForgeBucket();
        ResourceLocation id = new ResourceLocation("forge:bucketfilled");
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
    }
}
