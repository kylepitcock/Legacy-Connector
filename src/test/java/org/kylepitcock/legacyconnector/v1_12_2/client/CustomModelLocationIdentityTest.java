package org.kylepitcock.legacyconnector.v1_12_2.client;

import static org.junit.jupiter.api.Assertions.*;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.client.resources.IResourceManager;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.client.model.ICustomModelLoader;
import legacyconnector.v1_12_2.net.minecraftforge.client.model.IModel;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.ClientRegistrations1122;

class CustomModelLocationIdentityTest {
    private static final class Location extends ModelResourceLocation {
        final Object payload = new Object();
        Location() { super("identityfixture:block/test", "granite"); }
    }

    private static Object previousDist;
    private static Object previousLoadingModList;

    @org.junit.jupiter.api.BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        previousDist = dist.get(null);
        var instance = net.neoforged.fml.loading.LoadingModList.class.getDeclaredField("INSTANCE");
        instance.setAccessible(true);
        previousLoadingModList = instance.get(null);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @org.junit.jupiter.api.AfterAll static void restoreLoaderState() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, previousDist);
        var instance = net.neoforged.fml.loading.LoadingModList.class.getDeclaredField("INSTANCE");
        instance.setAccessible(true);
        instance.set(null, previousLoadingModList);
    }

    @Test void loaderReceivesMapperLocationAndItsPayload() throws Exception {
        Location location = new Location();
        IModel expected = new IModel() {};
        var expectedLocation = new java.util.concurrent.atomic.AtomicReference<>(location);
        var expectedModel = new java.util.concurrent.atomic.AtomicReference<>(expected);
        ICustomModelLoader loader = new ICustomModelLoader() {
            public boolean accepts(ResourceLocation value) { return value.toString().startsWith("identityfixture:"); }
            public IModel loadModel(ResourceLocation value) {
                assertSame(expectedLocation.get(), value);
                assertSame(expectedLocation.get().payload, ((Location) value).payload);
                return expectedModel.get();
            }
            public void onResourceManagerReload(IResourceManager manager) {}
        };
        var block = new legacyconnector.v1_12_2.net.minecraft.block.Block(legacyconnector.v1_12_2.net.minecraft.block.material.Material.ROCK);
        var name = new ResourceLocation("identityfixture", "block_identity");
        block.setRegistryName(name);
        // The isolated fixture constructs an unregistered adapter after vanilla bootstrap.
        // Normal mod loading does this while the registry is writable.
        var blockRegistry = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        var frozen = net.minecraft.core.MappedRegistry.class.getDeclaredField("frozen");
        frozen.setAccessible(true);
        boolean wasFrozen = frozen.getBoolean(blockRegistry);
        try {
            frozen.setBoolean(blockRegistry, false);
            block.mcc$modern = new org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block(block,
                    net.minecraft.world.level.block.state.BlockBehaviour.Properties.of());
        } finally {
            frozen.setBoolean(blockRegistry, wasFrozen);
        }
        org.kylepitcock.legacyconnector.v1_12_2.bridge.Registries1122.BLOCKS.registerVanilla(block);
        legacyconnector.v1_12_2.net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(block,
                ignored -> java.util.Map.of(block.getDefaultState(), location));
        ClientRegistrations1122.addModelLoader(loader);
        try {
            Models1122.invalidate();
            assertSame(location, Models1122.originalLocation(location.toString()));
            assertSame(expected, CustomModels1122.load(location.toString()));
            Location updated = new Location();
            legacyconnector.v1_12_2.net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(block,
                    ignored -> java.util.Map.of(block.getDefaultState(), updated));
            expectedLocation.set(updated);
            IModel updatedModel = new IModel() {};
            expectedModel.set(updatedModel);
            legacyconnector.v1_12_2.net.minecraftforge.client.model.ModelLoaderRegistry.clearModelCache(null);
            Models1122.invalidate();
            assertSame(updated, Models1122.originalLocation(updated.toString()));
            assertSame(updatedModel, CustomModels1122.load(updated.toString()));
        } finally {
            org.kylepitcock.legacyconnector.v1_12_2.bridge.Registries1122.BLOCKS.remove(name);
            legacyconnector.v1_12_2.net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(block, null);
            var field = ClientRegistrations1122.class.getDeclaredField("MODEL_LOADERS");
            field.setAccessible(true);
            ((java.util.List<?>) field.get(null)).remove(loader);
            legacyconnector.v1_12_2.net.minecraftforge.client.model.ModelLoaderRegistry.clearModelCache(null);
            Models1122.invalidate();
        }
    }
}
