package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The invocation handler of a {@code java.lang.reflect.Proxy} that a translated 1.20.1 mod builds (mods that reach a library only through reflection
 * implement its interfaces this way). The mod's handler still answers every call; two things of the 1.21.1 host are adapted around it:
 * <ul>
 *   <li>a checked exception the interface method does not declare (the handler reflected on a 1.20.1 member the host lacks, such as a removed
 *       constructor) would reach the library as an {@code UndeclaredThrowableException} and break its caller every tick: the method's default
 *       implementation answers instead (or the type's zero value), logged once per method;</li>
 *   <li>an attribute modifier map keyed by raw {@code Attribute}s (1.20.1) gets {@code Holder} keys, which 1.21.1 APIs (Curios 9's
 *       {@code getAttributeModifiers}) read.</li>
 * </ul>
 */
public final class LegacyProxyHandler implements InvocationHandler {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Proxy1201");
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();

    private final InvocationHandler handler;

    public LegacyProxyHandler(InvocationHandler handler) {
        this.handler = handler;
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        Object result;
        try {
            result = handler.invoke(proxy, method, args);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            if (declares(method, t)) throw t;
            if (REPORTED.add(method.getDeclaringClass().getName() + "." + method.getName())) {
                LOG.warn("A 1.20.1 mod's {} failed in {}.{} ({}); the default answer is used", handler.getClass().getName(),
                        method.getDeclaringClass().getName(), method.getName(), t.toString());
            }
            if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
            return zero(method.getReturnType());
        }
        return adapt(method, result);
    }

    private static boolean declares(Method method, Throwable t) {
        for (Class<?> c : method.getExceptionTypes()) if (c.isInstance(t)) return true;
        return false;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Object adapt(Method method, Object result) {
        if (result instanceof Multimap<?, ?> map && Multimap.class.isAssignableFrom(method.getReturnType()) && !map.isEmpty()) {
            boolean raw = false;
            for (Object k : map.keySet()) if (k instanceof Attribute) raw = true;
            if (!raw) return result;
            Multimap out = LinkedHashMultimap.create();
            for (Map.Entry<?, ?> e : map.entries()) {
                Object key = e.getKey() instanceof Attribute a ? BuiltInRegistries.ATTRIBUTE.wrapAsHolder(a) : e.getKey();
                out.put(key, e.getValue());
            }
            return out;
        }
        return result;
    }

    static Object zero(Class<?> type) {
        if (!type.isPrimitive() || type == void.class) return null;
        if (type == boolean.class) return false;
        if (type == char.class) return '\0';
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == float.class) return 0f;
        return 0d;
    }
}
