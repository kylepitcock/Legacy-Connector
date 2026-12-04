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
            ReflectionCompat.set(capacity, null, 123L);
            assertEquals(123L, capacity.getLong(null));
        } finally {
            setter.invokeExact(capacity, original);
        }
        assertTrue(Modifier.isFinal(ReflectionCompat.getModifiers(capacity)));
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
