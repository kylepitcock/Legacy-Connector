package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.DoubleSupplier;

/**
 * Create 0.5's {@code BlockStressDefaults.setNoImpact()/setImpact(d)/setCapacity(d)} returned a Registrate {@code NonNullUnaryOperator} that recorded a block's
 * stress values; Create 6 keeps them in the {@code BlockStressValues.IMPACTS/CAPACITIES} registries instead. These helpers return the same kind of operator
 * (a proxy: Registrate is not on this module's compile path) that registers the block there when Registrate registers it. The helpers return {@code Object}:
 * the verifier accepts an interface-typed argument for it.
 */
public final class StressCompat {
    private StressCompat() {
    }

    public static Object setNoImpact() {
        return operator(null, 0);
    }

    public static Object setImpact(double impact) {
        return operator("IMPACTS", impact);
    }

    public static Object setCapacity(double capacity) {
        return operator("CAPACITIES", capacity);
    }

    private static Class<?> create(String name) throws ClassNotFoundException {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        try {
            return Class.forName(name, false, cl);
        } catch (ClassNotFoundException e) {
            return Class.forName(name, false, StressCompat.class.getClassLoader());
        }
    }

    private static Object operator(String registry, double value) {
        try {
            Class<?> unary = create("com.tterrag.registrate.util.nullness.NonNullUnaryOperator");
            Class<?> consumer = create("com.tterrag.registrate.util.nullness.NonNullConsumer");
            Class<?> values = create("com.simibubi.create.api.stress.BlockStressValues");
            InvocationHandler apply = (proxy, m, args) -> {
                if (m.getDeclaringClass() == Object.class) return m.getName().equals("hashCode") ? 0 : m.getName().equals("equals") ? proxy == args[0] : "StressCompat";
                if (m.isDefault()) return InvocationHandler.invokeDefault(proxy, m, args);
                Object builder = args[0];
                if (registry != null) {
                    Object reg = values.getField(registry).get(null);
                    InvocationHandler onReg = (p2, m2, a2) -> {
                        if (m2.getDeclaringClass() == Object.class) return m2.getName().equals("hashCode") ? 0 : m2.getName().equals("equals") ? p2 == a2[0] : "StressCompat";
                        if (m2.isDefault()) return InvocationHandler.invokeDefault(p2, m2, a2);
                        Method register = null;
                        for (Method r : reg.getClass().getMethods()) if (r.getName().equals("register") && r.getParameterCount() == 2) register = r;
                        if (register != null) register.invoke(reg, a2[0], (DoubleSupplier) () -> value);
                        return null;
                    };
                    Object cb = Proxy.newProxyInstance(consumer.getClassLoader(), new Class<?>[] {consumer}, onReg);
                    for (Method b : builder.getClass().getMethods()) {
                        if (b.getName().equals("onRegister") && b.getParameterCount() == 1 && b.getParameterTypes()[0] == consumer) {
                            b.invoke(builder, cb);
                            break;
                        }
                    }
                }
                return builder;
            };
            return Proxy.newProxyInstance(unary.getClassLoader(), new Class<?>[] {unary}, apply);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("BlockStressDefaults bridge: Create/Registrate not available", e);
        }
    }
}
