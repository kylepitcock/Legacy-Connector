package org.kylepitcock.legacyconnector.compat.tinkers;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FoundryClientApi1122Test {
    @Test
    void initializesOnlyForTheAliasedClientProvider() {
        legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.common.ClientProxy.reset();

        assertFalse(FoundryClientApi1122.initialize("other", true, getClass().getClassLoader(), fakeProxyName()));
        assertFalse(FoundryClientApi1122.initialize("modernfoundry", false, getClass().getClassLoader(), fakeProxyName()));
        assertEquals(0, legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.common.ClientProxy.materialCalls);
    }

    @Test
    void runsOnlyTheRequiredRenderMaterialInitializerAndIsIdempotent() {
        legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.common.ClientProxy.reset();

        assertTrue(FoundryClientApi1122.initialize("modernfoundry", true, getClass().getClassLoader(), fakeProxyName()));
        assertFalse(FoundryClientApi1122.initialize("modernfoundry", true, getClass().getClassLoader(), fakeProxyName()));
        assertEquals(0, legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.common.ClientProxy.clientCalls);
        assertEquals(1, legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.common.ClientProxy.materialCalls);
    }

    private String fakeProxyName() {
        return "legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.common.ClientProxy";
    }
}
