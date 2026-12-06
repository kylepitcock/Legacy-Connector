package org.kylepitcock.legacyconnector.compat.jdk;

import java.lang.reflect.Field;

/** Java 8 field-accessor facade for legacy code using ReflectionFactory. */
public interface FieldAccessor {
    Field field();
    boolean writable();
    private void primitiveField() { if (!field().getType().isPrimitive()) throw new IllegalArgumentException("Not a primitive field"); }

    default Object get(Object target) throws IllegalAccessException { return field().get(target); }
    default boolean getBoolean(Object target) throws IllegalAccessException { return field().getBoolean(target); }
    default byte getByte(Object target) throws IllegalAccessException { return field().getByte(target); }
    default char getChar(Object target) throws IllegalAccessException { return field().getChar(target); }
    default short getShort(Object target) throws IllegalAccessException { return field().getShort(target); }
    default int getInt(Object target) throws IllegalAccessException { return field().getInt(target); }
    default long getLong(Object target) throws IllegalAccessException { return field().getLong(target); }
    default float getFloat(Object target) throws IllegalAccessException { return field().getFloat(target); }
    default double getDouble(Object target) throws IllegalAccessException { return field().getDouble(target); }

    default void set(Object target, Object value) throws IllegalAccessException {
        Field f = field();
        if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
            if (target == null) throw new NullPointerException();
            if (!f.getDeclaringClass().isInstance(target)) throw new IllegalArgumentException("Wrong field target");
        }
        if (!writable()) throw new IllegalAccessException("Final field is read-only: " + f);
        Class<?> type = f.getType();
        if (!type.isPrimitive()) {
            if (value != null && !type.isInstance(value)) throw new IllegalArgumentException("Wrong field value type");
        } else {
            if (value == null) throw new IllegalArgumentException("Null primitive field value");
            if (type == boolean.class) { if (!(value instanceof Boolean)) throw new IllegalArgumentException(); }
            else if (type == char.class) { if (!(value instanceof Character)) throw new IllegalArgumentException(); }
            else if (type == byte.class) { if (!(value instanceof Byte)) throw new IllegalArgumentException(); }
            else if (type == short.class) { if (!(value instanceof Byte || value instanceof Short)) throw new IllegalArgumentException(); }
            else {
                int rank = value instanceof Byte ? 1 : value instanceof Short ? 2 : value instanceof Character ? 2
                        : value instanceof Integer ? 3 : value instanceof Long ? 4 : value instanceof Float ? 5 : value instanceof Double ? 6 : 99;
                int max = type == int.class ? 3 : type == long.class ? 4 : type == float.class ? 5 : 6;
                if (rank > max) throw new IllegalArgumentException();
                if (value instanceof Character c) value = Integer.valueOf(c);
            }
        }
        ReflectionCompat.set(f, target, value);
    }
    default void setBoolean(Object target, boolean value) throws IllegalAccessException { primitiveField(); set(target, value); }
    default void setByte(Object target, byte value) throws IllegalAccessException { primitiveField(); set(target, value); }
    default void setChar(Object target, char value) throws IllegalAccessException { primitiveField(); set(target, value); }
    default void setShort(Object target, short value) throws IllegalAccessException { primitiveField(); set(target, value); }
    default void setInt(Object target, int value) throws IllegalAccessException { primitiveField(); set(target, value); }
    default void setLong(Object target, long value) throws IllegalAccessException { primitiveField(); set(target, value); }
    default void setFloat(Object target, float value) throws IllegalAccessException { primitiveField(); set(target, value); }
    default void setDouble(Object target, double value) throws IllegalAccessException { primitiveField(); set(target, value); }
}
