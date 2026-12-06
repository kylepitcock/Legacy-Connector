package org.kylepitcock.legacyconnector.v1_12_2;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Forge 1.12's annotated factory takes precedence over ordinary Java construction. */
final class LegacyModInstances1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector");
    private LegacyModInstances1122() {}

    static Object create(Class<?> type) throws ReflectiveOperationException {
        Method factory = null;
        for (Method candidate : type.getDeclaredMethods()) {
            if (!candidate.isAnnotationPresent(Mod.InstanceFactory.class)) continue;
            if (!Modifier.isStatic(candidate.getModifiers()) || candidate.getParameterCount() != 0) {
                LOG.warn("Ignoring invalid @Mod.InstanceFactory {}: it must be static and take no arguments", candidate);
            } else if (factory != null) {
                LOG.warn("Ignoring duplicate @Mod.InstanceFactory {} on {}", candidate, type.getName());
            } else {
                factory = candidate;
            }
        }
        if (factory != null) {
            factory.setAccessible(true);
            Object instance = factory.invoke(null);
            if (!type.isInstance(instance)) throw new IllegalStateException("@Mod.InstanceFactory " + factory + " did not return a " + type.getName());
            return instance;
        }
        var constants = type.getEnumConstants();
        if (constants != null && constants.length > 0) return constants[0];
        var ctor = type.getDeclaredConstructor();
        ctor.setAccessible(true);
        return ctor.newInstance();
    }
}
