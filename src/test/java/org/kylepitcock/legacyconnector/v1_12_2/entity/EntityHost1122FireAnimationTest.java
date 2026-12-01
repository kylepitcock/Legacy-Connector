package org.kylepitcock.legacyconnector.v1_12_2.entity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.entity.projectile.EntityFireball;
import legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EntityHost1122FireAnimationTest {
    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        var dist = FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, Dist.CLIENT);
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void honorsLegacyProjectileFireVisibility() throws ReflectiveOperationException {
        // The rendering predicate only needs the legacy entity. Bypass the game-world setup.
        var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var host = (BurningHost) ((sun.misc.Unsafe) unsafeField.get(null)).allocateInstance(BurningHost.class);
        var legacyField = EntityHost1122.class.getDeclaredField("legacy");
        legacyField.setAccessible(true);

        assertTrue(host.displayFireAnimation());
        legacyField.set(host, new TestFireball(host));
        assertTrue(host.displayFireAnimation());

        legacyField.set(host, new TestFireball(host) {
            @Override
            public boolean isBurning() {
                return false;
            }
        });
        assertTrue(host.isOnFire());
        assertFalse(host.displayFireAnimation());
    }

    private static class TestFireball extends EntityFireball {
        TestFireball(EntityHost1122 host) {
            super(host);
        }

        @Override
        public void onImpact(RayTraceResult result) {
        }
    }

    private static final class BurningHost extends EntityHost1122 {
        private BurningHost() {
            super(null, null, null);
        }

        @Override
        public boolean isOnFire() {
            return true;
        }
    }
}
