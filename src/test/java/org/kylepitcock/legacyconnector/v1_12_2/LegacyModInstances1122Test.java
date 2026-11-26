package org.kylepitcock.legacyconnector.v1_12_2;

import legacyconnector.v1_12_2.net.minecraftforge.fml.common.Mod;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;

import static org.junit.jupiter.api.Assertions.*;

class LegacyModInstances1122Test {
    static class SingletonMod {
        static int constructions;
        static final SingletonMod INSTANCE = new SingletonMod();
        private SingletonMod() { constructions++; }
        @Mod.InstanceFactory private static SingletonMod instance() { return INSTANCE; }
    }

    static class NormalMod { private NormalMod() {} }
    enum EnumMod { INSTANCE }
    static class InvalidFactoryMod {
        @Mod.InstanceFactory Object instance() { throw new AssertionError(); }
        @Mod.InstanceFactory static Object withArgument(int ignored) { throw new AssertionError(); }
    }
    static class ThrowingFactoryMod {
        @Mod.InstanceFactory static ThrowingFactoryMod instance() { throw new IllegalArgumentException("factory failed"); }
    }

    @Test void callsFactoryInsteadOfConstructingSecondInstance() throws Exception {
        assertSame(SingletonMod.INSTANCE, LegacyModInstances1122.create(SingletonMod.class));
        assertEquals(1, SingletonMod.constructions);
    }

    @Test void keepsConstructorAndEnumFallbacks() throws Exception {
        assertInstanceOf(NormalMod.class, LegacyModInstances1122.create(NormalMod.class));
        assertSame(EnumMod.INSTANCE, LegacyModInstances1122.create(EnumMod.class));
        assertInstanceOf(InvalidFactoryMod.class, LegacyModInstances1122.create(InvalidFactoryMod.class));
    }

    @Test void preservesFactoryFailures() {
        var failure = assertThrows(InvocationTargetException.class, () -> LegacyModInstances1122.create(ThrowingFactoryMod.class));
        assertInstanceOf(IllegalArgumentException.class, failure.getCause());
    }
}
