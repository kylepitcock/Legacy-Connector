package org.kylepitcock.legacyconnector.compat.jdk;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

/**
 * Replacement for {@code sun.reflect.ReflectionFactory}. The JDK class keeps only the serialization constructors (delegated to here); the
 * {@code newConstructorAccessor} that legacy mods used to build enum constants ({@code EnumRarity} and friends, which
 * {@code Constructor.newInstance} rejects) is rebuilt on a method handle, which has no enum check.
 */
public final class ReflectionFactory {
    private static final ReflectionFactory INSTANCE = new ReflectionFactory();

    private ReflectionFactory() {}

    public static ReflectionFactory getReflectionFactory() {
        return INSTANCE;
    }

    /** Java 8's field accessor is also used by legacy reflective final-field helpers. */
    public FieldAccessor newFieldAccessor(java.lang.reflect.Field field, boolean override) {
        java.util.Objects.requireNonNull(field);
        boolean isFinal = java.lang.reflect.Modifier.isFinal(ReflectionCompat.getModifiers(field));
        boolean writable = !isFinal || (override && !java.lang.reflect.Modifier.isStatic(field.getModifiers()));
        final java.lang.reflect.Field copy;
        try {
            copy = field.getDeclaringClass().getDeclaredField(field.getName());
        } catch (NoSuchFieldException e) {
            throw new IllegalArgumentException("Cannot obtain an independent field accessor for " + field, e);
        }
        ReflectionCompat.setAccessible(copy, true);
        return new FieldAccessor() {
            @Override public java.lang.reflect.Field field() { return copy; }
            @Override public boolean writable() { return writable; }
        };
    }

    public ConstructorAccessor newConstructorAccessor(Constructor<?> constructor) {
        constructor.setAccessible(true);
        final MethodHandle handle;
        try {
            handle = MethodHandles.lookup().unreflectConstructor(constructor).asSpreader(Object[].class, constructor.getParameterCount());
        } catch (IllegalAccessException e) {
            throw new IllegalArgumentException(e);
        }
        return args -> {
            try {
                return handle.invoke(args == null ? new Object[0] : args);
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable t) {
                throw new InvocationTargetException(t);
            }
        };
    }

    public Constructor<?> newConstructorForSerialization(Class<?> cl, Constructor<?> constructorToCall) {
        return sun.reflect.ReflectionFactory.getReflectionFactory().newConstructorForSerialization(cl, constructorToCall);
    }

    public Constructor<?> newConstructorForSerialization(Class<?> cl) {
        return sun.reflect.ReflectionFactory.getReflectionFactory().newConstructorForSerialization(cl);
    }
}
