package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.entity.Entity;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.v1_7_10.entity.LegacyEntityHost;
import sun.misc.Unsafe;

/** Verifies client-only spawned entities receive unique negative IDs so they cannot collide with server entity IDs. */
class EntityBridgeClientIdTest {
    @org.junit.jupiter.api.BeforeAll
    static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void nextClientEntityIdIsStrictlyNegativeAndDistinct() {
        int a = EntityBridge.nextClientEntityId();
        int b = EntityBridge.nextClientEntityId();
        assertTrue(a <= -1001);
        assertTrue(b < a);
        assertNotEquals(a, b);
    }

    @Test
    void assignClientOnlyIdReplacesNonNegativeIdAndPreservesNegativeId() throws Exception {
        var f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);

        Entity modern = (Entity) unsafe.allocateInstance(LegacyEntityHost.class);
        modern.setId(42);
        EntityBridge.assignClientOnlyId(modern);
        assertTrue(modern.getId() < 0, "expected negative client entity id, got " + modern.getId());

        modern.setId(-77);
        EntityBridge.assignClientOnlyId(modern);
        assertEquals(-77, modern.getId());
    }
}
