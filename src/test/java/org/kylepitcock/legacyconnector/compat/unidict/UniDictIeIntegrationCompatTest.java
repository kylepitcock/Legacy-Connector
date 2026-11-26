package org.kylepitcock.legacyconnector.compat.unidict;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UniDictIeIntegrationCompatTest {
    @Test
    void onlySkipsTheLegacyIeRecipeListIntegrationWhenNativeIeReplacesIt() {
        assertTrue(UniDictIeIntegrationCompat.shouldSkip("wanion.unidict.integration.IEIntegration", true));
        assertFalse(UniDictIeIntegrationCompat.shouldSkip("wanion.unidict.integration.IEIntegration", false));
        assertFalse(UniDictIeIntegrationCompat.shouldSkip("wanion.unidict.integration.MekanismIntegration", true));
    }

    @Test
    void skipsOnlyTheMissingLegacyIeVillagerReflectionBranch() {
        assertTrue(UniDictIeIntegrationCompat.shouldTreatLegacyIeAsUnavailable("immersiveengineering", true));
        assertFalse(UniDictIeIntegrationCompat.shouldTreatLegacyIeAsUnavailable("immersiveengineering", false));
        assertFalse(UniDictIeIntegrationCompat.shouldTreatLegacyIeAsUnavailable("railcraft", true));
    }

    @Test
    void preservesOtherUniDictModuleRegistrations() {
        var manager = new Manager();
        assertTrue(UniDictIeIntegrationCompat.addIntegration(manager, OtherIntegration.class, true));
        assertTrue(manager.integrations.contains(OtherIntegration.class));
    }

    public static final class Manager {
        private final Set<Class<?>> integrations = new HashSet<>();

        public boolean add(Class<?> integration) {
            return integrations.add(integration);
        }
    }

    static final class OtherIntegration {}
}
