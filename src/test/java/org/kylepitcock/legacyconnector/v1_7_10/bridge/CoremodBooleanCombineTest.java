package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Array;
import org.junit.jupiter.api.Test;

class CoremodBooleanCombineTest {
    @Test void bitwiseHookOperationsPreserveTheOriginalValue() {
        for (boolean old : new boolean[]{false, true}) for (boolean hook : new boolean[]{false, true}) {
            assertEquals(old & hook, CoremodSites.booleanOperation("iand", old, hook));
            assertEquals(old | hook, CoremodSites.booleanOperation("ior", old, hook));
            assertEquals(old ^ hook, CoremodSites.booleanOperation("ixor", old, hook));
            assertEquals(hook, CoremodSites.booleanOperation("", old, hook));
        }
    }

    @Test void integerBitOperationsAreNotArithmeticSubtraction() {
        assertEquals(2, CoremodSites.arithmetic("iand", 6, 3));
        assertEquals(7, CoremodSites.arithmetic("ior", 6, 3));
        assertEquals(5, CoremodSites.arithmetic("ixor", 6, 3));
    }

    public static int consumesCurrent(int value) { return 3; }
    public static boolean permits() { return true; }

    private static CoremodSites.Site boundSite(String method, String op, boolean takesCurrent) throws Exception {
        var type = Class.forName(CoremodSites.class.getName() + "$Bound");
        var ctor = type.getDeclaredConstructors()[0]; ctor.setAccessible(true);
        var raw = takesCurrent ? MethodHandles.lookup().findStatic(CoremodBooleanCombineTest.class, method, MethodType.methodType(int.class, int.class))
                : MethodHandles.lookup().findStatic(CoremodBooleanCombineTest.class, method, MethodType.methodType(boolean.class));
        int count = takesCurrent ? 1 : 0;
        var handle = raw.asType(raw.type().generic().changeReturnType(Object.class)).asSpreader(Object[].class, count)
                .asType(MethodType.methodType(Object.class, Object[].class));
        Object bound = ctor.newInstance(method, handle, takesCurrent ? new int[]{0} : new int[0], new Class<?>[count],
                new Object[count], false, getClassLoader(), null, op);
        Object hooks = Array.newInstance(type, 1); Array.set(hooks, 0, bound);
        var siteCtor = CoremodSites.Site.class.getDeclaredConstructor(String.class, Class[].class, String[].class);
        siteCtor.setAccessible(true);
        var site = siteCtor.newInstance("test", new Class<?>[]{takesCurrent ? int.class : boolean.class}, new String[0]);
        var field = CoremodSites.Site.class.getDeclaredField("hooks"); field.setAccessible(true); field.set(site, hooks);
        return site;
    }

    private static ClassLoader getClassLoader() { return CoremodBooleanCombineTest.class.getClassLoader(); }

    @Test void siteCombinesConsumedValueOnlyWhenTheScannerFoundDup() throws Exception {
        assertEquals(2, boundSite("consumesCurrent", "iand_dup", true).modify(0, 6));
        assertEquals(3, boundSite("consumesCurrent", "iand", true).modify(0, 6));
        assertEquals(false, boundSite("permits", "iand", false).modify(0, false));
    }
}
