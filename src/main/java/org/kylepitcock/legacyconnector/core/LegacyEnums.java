package org.kylepitcock.legacyconnector.core;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import org.kylepitcock.legacyconnector.compat.jdk.ReflectionCompat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Forge's runtime enum extension ({@code EnumHelper}) for every legacy version. Works for any enum (shim, synthesized or
 * the mod's own): the constant is built through a method handle (reflection refuses to construct enums) and appended
 * to {@code $VALUES}.
 */
public final class LegacyEnums {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/EnumHelper");

    private LegacyEnums() {}

    /** Parameter types inferred from the values (boxed types matched against primitive constructor parameters). */
    public static <T extends Enum<?>> T add(Class<T> enumType, String enumName, Object... paramValues) {
        if (!Enum.class.isAssignableFrom(enumType)) return addPseudo(enumType, enumName, null, paramValues);
        for (Constructor<?> c : enumType.getDeclaredConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            if (p.length != paramValues.length + 2) continue;
            Class<?>[] user = java.util.Arrays.copyOfRange(p, 2, p.length);
            if (matches(user, paramValues)) return add(enumType, enumName, user, paramValues);
        }
        LOG.warn("No constructor of {} matches {} for {}", enumType.getName(), java.util.Arrays.toString(paramValues), enumName);
        return null;
    }

    /** Counterpart of add for shim tiers implemented as extensible classes. Their constructors register the constant. */
    public static synchronized Object addClassConstant(Class<?> type, String name, Class<?>[] types, Object[] values) {
        try {
            var constantName = type.getMethod("name");
            for (Object constant : (Object[]) type.getMethod("values").invoke(null)) {
                if (name.equals(constantName.invoke(constant))) return constant;
            }
            Class<?>[] signature = new Class<?>[types.length + 1];
            signature[0] = String.class;
            System.arraycopy(types, 0, signature, 1, types.length);
            Object[] args = new Object[values.length + 1];
            args[0] = name;
            System.arraycopy(values, 0, args, 1, values.length);
            return type.getConstructor(signature).newInstance(args);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalArgumentException("Could not construct " + type.getName() + "." + name, ex);
        }
    }

    public static Object addClassConstant(Class<?> type, String name, Object[] values) {
        for (Constructor<?> constructor : type.getConstructors()) {
            Class<?>[] signature = constructor.getParameterTypes();
            if (signature.length != values.length + 1 || signature[0] != String.class) continue;
            Class<?>[] user = java.util.Arrays.copyOfRange(signature, 1, signature.length);
            if (matches(user, values)) return addClassConstant(type, name, user, values);
        }
        throw new IllegalArgumentException("No matching constructor for " + type.getName() + "." + name);
    }

    public static Object addClassConstant(Class<?>[][] map, Class<?> type, String name, Object[] values) {
        for (Class<?>[] entry : map) {
            if (entry.length > 0 && entry[0] == type) {
                return addClassConstant(type, name, java.util.Arrays.copyOfRange(entry, 1, entry.length), values);
            }
        }
        return null;
    }

    /** Forge's form with a table of {enum class, parameter types...} rows. */
    public static <T extends Enum<?>> T add(Class<?>[][] map, Class<T> enumType, String enumName, Object... paramValues) {
        for (Class<?>[] lookup : map) {
            if (lookup[0] == enumType) return add(enumType, enumName, java.util.Arrays.copyOfRange(lookup, 1, lookup.length), paramValues);
        }
        return null;
    }

    /** Adds (or returns the existing) constant {@code enumName}, built by the constructor taking {@code paramTypes}. */
    @SuppressWarnings("unchecked")
    public static synchronized <T extends Enum<?>> T add(Class<T> enumType, String enumName, Class<?>[] paramTypes, Object[] paramValues) {
        if (!Enum.class.isAssignableFrom(enumType)) return addPseudo(enumType, enumName, paramTypes, paramValues);
        try {
            Field valuesField = valuesField(enumType);
            T[] previous = (T[]) valuesField.get(null);
            for (T existing : previous) if (existing.name().equals(enumName)) return existing;

            Class<?>[] all = new Class<?>[paramTypes.length + 2];
            all[0] = String.class;
            all[1] = int.class;
            System.arraycopy(paramTypes, 0, all, 2, paramTypes.length);
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(enumType, MethodHandles.lookup());
            // asFixedArity: an enum constructor ending in a varargs parameter must receive its array as given, not be re-collected
            MethodHandle ctor = lookup.findConstructor(enumType, MethodType.methodType(void.class, all)).asFixedArity();
            Object[] args = new Object[all.length];
            args[0] = enumName;
            args[1] = previous.length;
            System.arraycopy(paramValues, 0, args, 2, paramValues.length);
            T value = (T) ctor.invokeWithArguments(args);

            T[] values = (T[]) Array.newInstance(enumType, previous.length + 1);
            System.arraycopy(previous, 0, values, 0, previous.length);
            values[previous.length] = value;
            ReflectionCompat.set(valuesField, null, values);
            resetEnumCaches(enumType);
            return value;
        } catch (Throwable t) {
            LOG.error("Could not add {} to {}", enumName, enumType.getName(), t);
            return null;
        }
    }

    /**
     * A shim class that stands in for a legacy enum with a class holding {@code values()} (e.g. {@code MusicTicker.MusicType}): its
     * constructor takes (name, params...) and registers the instance itself, so there is no {@code $VALUES} to extend.
     */
    @SuppressWarnings("unchecked")
    private static <T> T addPseudo(Class<?> type, String name, Class<?>[] paramTypes, Object[] paramValues) {
        try {
            for (Object existing : (Object[]) type.getMethod("values").invoke(null)) {
                if (String.valueOf(existing).equals(name)) return (T) existing;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // no values(): just construct
        }
        for (Constructor<?> c : type.getDeclaredConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            if (p.length != paramValues.length + 1 || p[0] != String.class) continue;
            Class<?>[] user = java.util.Arrays.copyOfRange(p, 1, p.length);
            if (paramTypes != null ? !java.util.Arrays.equals(user, paramTypes) : !matches(user, paramValues)) continue;
            try {
                c.setAccessible(true);
                Object[] args = new Object[p.length];
                args[0] = name;
                System.arraycopy(paramValues, 0, args, 1, paramValues.length);
                return (T) c.newInstance(args);
            } catch (ReflectiveOperationException e) {
                LOG.error("Could not add {} to {}", name, type.getName(), e);
                return null;
            }
        }
        LOG.warn("No constructor of {} matches {} for {}", type.getName(), java.util.Arrays.toString(paramValues), name);
        return null;
    }

    /** Writes a field even when it is final (static finals included), as Forge's {@code setFailsafeFieldValue} did. */
    public static void setFailsafeFieldValue(Field field, Object target, Object value) throws IllegalAccessException {
        try {
            field.setAccessible(true);
        } catch (RuntimeException ignored) {
            // the Unsafe fallback of ReflectionCompat.set does not need access checks
        }
        ReflectionCompat.set(field, target, value);
    }

    private static Field valuesField(Class<?> enumType) throws NoSuchFieldException {
        for (Field f : enumType.getDeclaredFields()) {
            if (f.isSynthetic() && Modifier.isStatic(f.getModifiers()) && f.getType().isArray() && f.getType().getComponentType() == enumType) {
                f.setAccessible(true);
                return f;
            }
        }
        Field f = enumType.getDeclaredField("$VALUES");
        f.setAccessible(true);
        return f;
    }

    /** Class caches values() results; drop them so valueOf/EnumMap see the new constant. */
    private static void resetEnumCaches(Class<?> enumType) {
        for (String name : new String[] {"enumConstants", "enumConstantDirectory"}) {
            try {
                Field f = Class.class.getDeclaredField(name);
                ReflectionCompat.set(f, enumType, null);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // best effort; values() itself reads $VALUES
            }
        }
    }

    private static boolean matches(Class<?>[] types, Object[] values) {
        for (int i = 0; i < types.length; i++) {
            Object v = values[i];
            Class<?> t = types[i].isPrimitive() ? box(types[i]) : types[i];
            if (v != null && !t.isInstance(v)) return false;
            if (v == null && types[i].isPrimitive()) return false;
        }
        return true;
    }

    private static Class<?> box(Class<?> p) {
        return MethodType.methodType(p).wrap().returnType();
    }
}
