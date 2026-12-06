package org.kylepitcock.legacyconnector.v1_12_2.compat.srparasites;

import legacyconnector.v1_12_2.net.minecraft.entity.Entity;

/** Preserves SRP's horizontal position lock across the modern living-entity movement step. */
public final class SrpStationary1122 {
    private static final String STATIONARY_BASE = "com.dhanantry.scapeandrunparasites.entity.ai.misc.EntityPStationary";

    private SrpStationary1122() {}

    public static boolean isStationary(Entity entity) {
        if (entity == null) return false;
        for (Class<?> type = entity.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().equals(STATIONARY_BASE)) return true;
        }
        return false;
    }

    public static void restoreHorizontalPosition(Entity entity, double x, double z) {
        Entity.mcc$set$posX(entity, x);
        Entity.mcc$set$posZ(entity, z);
        Entity.mcc$set$motionX(entity, 0.0D);
        Entity.mcc$set$motionZ(entity, 0.0D);
    }
}
