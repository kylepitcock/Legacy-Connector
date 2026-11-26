package org.kylepitcock.legacyconnector.compat.acintegration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.openzen.zencode.java.ZenCodeType;

class ACIIntegrationBindingTest {
    @Test
    void exposesEveryAciZenClassAndScriptUsedMethod() {
        assertBinding(Crystallizer.class, "mods.abyssalcraft.Crystallizer", "addCrystallization",
                "addSingleCrystallization", "removeCrystallizationInput", "removeCrystallizationOutput");
        assertBinding(Transmutator.class, "mods.abyssalcraft.Transmutator", "addTransmutation",
                "removeTransmutationInput", "removeTransmutationOutput");
        assertBinding(InfusionRitual.class, "mods.abyssalcraft.InfusionRitual", "addRitual", "removeRitual");
        assertBinding(Materializer.class, "mods.abyssalcraft.Materializer", "addMaterialization", "removeMaterialization");
        assertBinding(SummonRitual.class, "mods.abyssalcraft.SummonRitual", "addRitual", "removeRitual");
        assertBinding(CreationRitual.class, "mods.abyssalcraft.CreationRitual", "removeRitual");
        assertBinding(Rituals.class, "mods.abyssalcraft.Rituals", "removeRitual");
    }

    @Test
    void crystallizerOperationsReachTheOriginalApiInOrder() {
        var item = ACIIntegrationBridge.legacyItemStackType();
        ACIIntegrationBridge.crystallizer("addCrystallization", new Class<?>[]{item, item, item, float.class}, null, null, null, 0.35f);
        ACIIntegrationBridge.crystallizer("addSingleCrystallization", new Class<?>[]{item, item, float.class}, null, null, 0.2f);
        ACIIntegrationBridge.crystallizer("removeCrystallizationInput", new Class<?>[]{item}, new Object[]{null});
        ACIIntegrationBridge.crystallizer("removeCrystallizationOutput", new Class<?>[]{item}, new Object[]{null});

        assertEquals(List.of("addCrystallization", "addSingleCrystallization",
                "removeCrystallizationInput", "removeCrystallizationOutput"),
                com.shinoow.acintegration.integrations.minetweaker.Crystallizer.TASKS);
    }

    @Test
    void resolvesRelocatedAciWhenTheOriginalPackageIsUnavailable() throws Exception {
        ClassLoader hideOriginalAci = new ClassLoader(getClass().getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("com.shinoow.acintegration.integrations.minetweaker.")) {
                    throw new ClassNotFoundException(name);
                }
                return super.loadClass(name, resolve);
            }
        };

        assertEquals(legacyconnector_relocated.sbs_1_12_2.com.shinoow.acintegration.integrations.minetweaker.Crystallizer.class,
                ACIIntegrationBridge.loadApi("Crystallizer", hideOriginalAci));
    }

    private static void assertBinding(Class<?> type, String zenName, String... methodNames) {
        assertEquals(zenName, type.getAnnotation(ZenCodeType.Name.class).value());
        ZenRegister register = type.getAnnotation(ZenRegister.class);
        assertTrue(register != null);
        assertEquals(List.of("acintegration"), List.of(register.modDeps()));
        var actual = java.util.Arrays.stream(type.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(ZenCodeType.Method.class))
                .map(method -> method.getName()).distinct().sorted().toList();
        assertEquals(java.util.Arrays.stream(methodNames).sorted().toList(), actual, type.getName());
    }
}
