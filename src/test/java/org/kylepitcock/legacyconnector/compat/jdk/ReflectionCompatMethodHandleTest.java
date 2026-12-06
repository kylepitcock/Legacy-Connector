package org.kylepitcock.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;

class ReflectionCompatMethodHandleTest {
    static class Fixture {
        static final long CAPACITY = Long.parseLong("10");
        final long instanceCapacity = Long.parseLong("9");
        int normal;
    }

    @Test void methodHandleModifierSetterAllowsLegacyReflectionWrites() throws Throwable {
        Field modifiers = ReflectionCompat.getDeclaredField(Field.class, "modifiers");
        ReflectionCompat.setAccessible(modifiers, true);
        var setter = ReflectionCompat.unreflectSetter(MethodHandles.lookup(), modifiers);
        assertEquals(MethodType.methodType(void.class, Field.class, int.class), setter.type());
        Field capacity = Fixture.class.getDeclaredField("CAPACITY");
        assertTrue(Modifier.isFinal(ReflectionCompat.getModifiers(capacity)));
        int original = capacity.getModifiers();
        try {
            setter.invokeExact(capacity, original & ~Modifier.FINAL);
            assertFalse(Modifier.isFinal(ReflectionCompat.getModifiers(capacity)));
            Field another = Fixture.class.getDeclaredField("CAPACITY");
            assertNotSame(capacity, another);
            assertTrue(Modifier.isFinal(ReflectionCompat.getModifiers(another)), "other reflection objects retain their modifiers");
            ReflectionCompat.setAccessible(capacity, true);
            var targetSetter = ReflectionCompat.unreflectSetter(MethodHandles.lookup(), capacity);
            assertEquals(MethodType.methodType(void.class, long.class), targetSetter.type());
            targetSetter.invokeExact(123L);
            assertEquals(123L, capacity.getLong(null));
        } finally {
            setter.invokeExact(capacity, original);
        }
        assertTrue(Modifier.isFinal(ReflectionCompat.getModifiers(capacity)));
    }

    @Test void instanceSetterRetainsItsExactSignature() throws Throwable {
        Field modifiers = ReflectionCompat.getDeclaredField(Field.class, "modifiers");
        ReflectionCompat.setAccessible(modifiers, true);
        var modifierSetter = ReflectionCompat.unreflectSetter(MethodHandles.lookup(), modifiers);
        Field field = Fixture.class.getDeclaredField("instanceCapacity");
        ReflectionCompat.setAccessible(field, true);
        modifierSetter.invokeExact(field, field.getModifiers() & ~Modifier.FINAL);
        var setter = ReflectionCompat.unreflectSetter(MethodHandles.lookup(), field);
        assertEquals(MethodType.methodType(void.class, Fixture.class, long.class), setter.type());
        Fixture target = new Fixture();
        setter.invokeExact(target, 456L);
        assertEquals(456L, field.getLong(target));
    }

    @Test void rejectsNullLikeTheJdk() {
        assertThrows(NullPointerException.class, () -> ReflectionCompat.unreflectSetter(MethodHandles.lookup(), null));
        assertThrows(NullPointerException.class, () -> ReflectionCompat.getModifiers(null));
    }

    @Test void nullModifierTargetFailsLikeAnInstanceField() throws Throwable {
        Field modifiers = ReflectionCompat.getDeclaredField(Field.class, "modifiers");
        ReflectionCompat.setAccessible(modifiers, true);
        var modifierSetter = ReflectionCompat.unreflectSetter(MethodHandles.lookup(), modifiers);
        assertThrows(NullPointerException.class, () -> { Field nullField = null; modifierSetter.invokeExact(nullField, 0); });
    }

    @Test void crossPackageProtectedLookupRetainsNarrowReceiver() throws Throwable {
        Field modifiers = ReflectionCompat.getDeclaredField(Field.class, "modifiers");
        ReflectionCompat.setAccessible(modifiers, true);
        var modifierSetter = ReflectionCompat.unreflectSetter(MethodHandles.lookup(), modifiers);
        Field field = accessbase.ProtectedBase.class.getDeclaredField("value");
        modifierSetter.invokeExact(field, field.getModifiers() & ~Modifier.FINAL);
        var lookup = accesssub.ProtectedChild.lookup();
        var setter = ReflectionCompat.unreflectSetter(lookup, field);
        assertEquals(MethodType.methodType(void.class, accesssub.ProtectedChild.class, long.class), setter.type());
        var target = new accesssub.ProtectedChild();
        setter.invokeExact(target, 555L);
        assertEquals(555L, target.read());
        assertThrows(ClassCastException.class, () -> setter.invoke(new accessbase.ProtectedBase(), 444L));
    }

    @Test void markedFieldDoesNotBypassLookupVisibility() throws Throwable {
        Field modifiers = ReflectionCompat.getDeclaredField(Field.class, "modifiers");
        ReflectionCompat.setAccessible(modifiers, true);
        var modifierSetter = ReflectionCompat.unreflectSetter(MethodHandles.lookup(), modifiers);
        Field field = Fixture.class.getDeclaredField("CAPACITY");
        modifierSetter.invokeExact(field, field.getModifiers() & ~Modifier.FINAL);
        assertThrows(IllegalAccessException.class, () -> ReflectionCompat.unreflectSetter(MethodHandles.publicLookup(), field));
    }

    @Test void ordinarySetterPreservesTheOriginalLookupAndType() throws Throwable {
        Field field = Fixture.class.getDeclaredField("normal");
        var setter = ReflectionCompat.unreflectSetter(MethodHandles.lookup(), field);
        Fixture target = new Fixture();
        setter.invokeExact(target, 7);
        assertEquals(7, target.normal);
        assertEquals(field.getModifiers(), ReflectionCompat.getModifiers(field));
    }
}
