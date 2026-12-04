package org.kylepitcock.legacyconnector.v1_12_2.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122;

class AttackInteraction1122Test {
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
    void entityHostHonorsLegacyAttackRejection() throws ReflectiveOperationException {
        verifyAttackInteraction(EntityHost1122.class);
    }

    @Test
    void mobHostHonorsLegacyAttackRejection() throws ReflectiveOperationException {
        verifyAttackInteraction(MobHost1122.class);
    }

    private static void verifyAttackInteraction(Class<? extends net.minecraft.world.entity.Entity> hostClass)
            throws ReflectiveOperationException {
        var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        // Attack dispatch only needs the legacy object; no level or entity tick is involved.
        var host = (net.minecraft.world.entity.Entity) unsafe.allocateInstance(hostClass);
        var attacker = (EntityHost1122) unsafe.allocateInstance(EntityHost1122.class);
        var attackerView = new AttackGate(attacker);
        EntityBridge1122.bind(attackerView, attacker);

        assertFalse(host.skipAttackInteraction(attacker));

        var gate = new AttackGate(host);
        var legacyField = hostClass.getDeclaredField("legacy");
        legacyField.setAccessible(true);
        legacyField.set(host, gate);
        gate.rejectAttack = true;

        assertTrue(host.skipAttackInteraction(attacker));
        assertSame(attackerView, gate.lastAttacker);
        assertEquals(1, gate.calls);

        gate.rejectAttack = false;
        assertFalse(host.skipAttackInteraction(attacker));
        assertSame(attackerView, gate.lastAttacker);
        assertEquals(2, gate.calls);
    }

    private static final class AttackGate extends Entity {
        private boolean rejectAttack;
        private Entity lastAttacker;
        private int calls;

        private AttackGate(net.minecraft.world.entity.Entity modern) {
            super(modern);
        }

        @Override
        public boolean hitByEntity(Entity attacker) {
            lastAttacker = attacker;
            calls++;
            return rejectAttack;
        }
    }
}
