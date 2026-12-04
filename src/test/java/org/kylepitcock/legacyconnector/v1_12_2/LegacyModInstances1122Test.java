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
    static class FactoryParent {
        @Mod.InstanceFactory static FactoryParent parentFactory() { throw new AssertionError("inherited factory called"); }
    }
    static class FactoryChild extends FactoryParent { private FactoryChild() {} }
    static class DuplicateFactoryMod {
        static int calls;
        @Mod.InstanceFactory static DuplicateFactoryMod first() { calls++; return new DuplicateFactoryMod(); }
        @Mod.InstanceFactory static DuplicateFactoryMod second() { calls++; return new DuplicateFactoryMod(); }
    }
    static class NullFactoryMod { @Mod.InstanceFactory static NullFactoryMod instance() { return null; } }
    static class WrongFactoryMod { @Mod.InstanceFactory static Object instance() { return new Object(); } }
    static class NoDefaultConstructorMod { NoDefaultConstructorMod(int ignored) {} }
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

    @Test void ignoresInheritedFactoriesAndInvokesOnlyOneDuplicate() throws Exception {
        assertInstanceOf(FactoryChild.class, LegacyModInstances1122.create(FactoryChild.class));
        DuplicateFactoryMod.calls = 0;
        assertInstanceOf(DuplicateFactoryMod.class, LegacyModInstances1122.create(DuplicateFactoryMod.class));
        assertEquals(1, DuplicateFactoryMod.calls);
    }

    @Test void rejectsUnusableFactoryResultsAndMissingConstructor() {
        assertThrows(IllegalStateException.class, () -> LegacyModInstances1122.create(NullFactoryMod.class));
        assertThrows(IllegalStateException.class, () -> LegacyModInstances1122.create(WrongFactoryMod.class));
        assertThrows(NoSuchMethodException.class, () -> LegacyModInstances1122.create(NoDefaultConstructorMod.class));
    }

    @Test void preservesFactoryFailures() {
        var failure = assertThrows(InvocationTargetException.class, () -> LegacyModInstances1122.create(ThrowingFactoryMod.class));
        assertInstanceOf(IllegalArgumentException.class, failure.getCause());
    }
}
