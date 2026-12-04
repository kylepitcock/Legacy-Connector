package org.kylepitcock.legacyconnector.compat.jdk;

import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import static org.junit.jupiter.api.Assertions.*;

class FieldAccessorTest {
    static final class Holder {
        static final Object INSTANCE = null;
        int count;
        private int secret;
        final int instanceFinal = 1;
        long wide;
    }

    @Test
    void java8FinalFieldHelperSequenceUpdatesOriginalStaticField() throws Exception {
        Field target = Holder.class.getDeclaredField("INSTANCE");
        ReflectionCompat.setAccessible(target, true);
        Field modifiers = ReflectionCompat.getDeclaredField(Field.class, "modifiers");
        ReflectionCompat.setAccessible(modifiers, true);
        ReflectionCompat.setInt(modifiers, target, ReflectionCompat.getModifiers(target) & ~Modifier.FINAL);
        var factory = ReflectionFactory.getReflectionFactory();
        var method = ReflectionFactory.class.getDeclaredMethod("newFieldAccessor", Field.class, boolean.class);
        Object accessor = method.invoke(factory, target, false);
        Object expected = new Object();
        FieldAccessor.class.getDeclaredMethod("set", Object.class, Object.class).invoke(accessor, null, expected);
        assertSame(expected, target.get(null));
    }

    @Test
    void accessorsHandlePrimitiveAndInstanceFields() throws Exception {
        Holder target = new Holder();
        Field field = Holder.class.getDeclaredField("count");
        FieldAccessor accessor = ReflectionFactory.getReflectionFactory().newFieldAccessor(field, true);
        accessor.setInt(target, 42);
        assertEquals(42, accessor.getInt(target));
        assertEquals(42L, accessor.getLong(target));
    }
    @Test
    void java8FactoryAccessAndFinalFieldRules() throws Exception {
        Holder target = new Holder();
        ReflectionFactory factory = ReflectionFactory.getReflectionFactory();
        Field secret = Holder.class.getDeclaredField("secret");
        assertFalse(secret.isAccessible());
        FieldAccessor privateField = factory.newFieldAccessor(secret, false);
        assertFalse(secret.isAccessible());
        privateField.setInt(target, 7);
        assertEquals(7, privateField.getInt(target));
        Field instanceFinal = Holder.class.getDeclaredField("instanceFinal");
        assertThrows(IllegalAccessException.class, () -> factory.newFieldAccessor(instanceFinal, false).setInt(target, 2));
        factory.newFieldAccessor(instanceFinal, true).setInt(target, 2);
        assertEquals(2, instanceFinal.getInt(target));
        Field staticFinal = Holder.class.getDeclaredField("INSTANCE");
        assertThrows(IllegalAccessException.class, () -> factory.newFieldAccessor(staticFinal, false).set(null, new Object()));
        assertThrows(IllegalAccessException.class, () -> factory.newFieldAccessor(staticFinal, true).set(null, new Object()));
    }

    @Test
    void rejectsWrongTypesAndSupportsPrimitiveWidening() throws Exception {
        Holder target = new Holder();
        var factory = ReflectionFactory.getReflectionFactory();
        FieldAccessor wide = factory.newFieldAccessor(Holder.class.getDeclaredField("wide"), false);
        wide.setChar(target, 'x');
        assertEquals(120L, wide.getLong(target));
        assertThrows(IllegalArgumentException.class, () -> wide.setDouble(target, 1.5));
        assertThrows(IllegalArgumentException.class, () -> wide.set(new Object(), 1L));
        FieldAccessor ref = factory.newFieldAccessor(StringHolder.class.getDeclaredField("value"), false);
        assertThrows(IllegalArgumentException.class, () -> ref.set(new StringHolder(), new Object()));
        assertThrows(IllegalArgumentException.class, () -> ref.setInt(new StringHolder(), 1));
    }

    static final class StringHolder { String value; }

}
