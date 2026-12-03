package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;

class UniversalBucketConcurrency1122Test {
    @Test
    void bucketAndVanillaInitializationDoNotDeadlock() throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var flag = legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry.class.getDeclaredField("universalBucket");
        flag.setAccessible(true);
        boolean wasEnabled = flag.getBoolean(null);
        legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry.enableUniversalBucket();
        var start = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2, task -> { Thread t = new Thread(task); t.setDaemon(true); return t; });
        try {
            var bucket = pool.submit(() -> { start.await(); Registries1122.registerForgeBucket(); return null; });
            var vanilla = pool.submit(() -> { start.await(); Vanilla1122.ensureLoaded(); return null; });
            assertNull(bucket.get(15, TimeUnit.SECONDS));
            assertNull(vanilla.get(15, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
            if (!wasEnabled) Registries1122.ITEMS.remove(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation("forge:bucketfilled"));
            flag.setBoolean(null, wasEnabled);
        }
    }
}
