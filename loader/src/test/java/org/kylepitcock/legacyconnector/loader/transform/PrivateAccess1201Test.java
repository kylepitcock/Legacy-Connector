package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PrivateAccess1201Test {
    @Test
    void packagePrivateGameMethodsAreIndexedForOpening() {
        // public in 1.20.1, package-private in 1.21.1: LDLib's model renderer calls it (#322)
        assertTrue(McMembers1201.hidden("net/minecraft/client/resources/model/ModelBakery").methods()
                .contains("getModel(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/resources/model/UnbakedModel;"));
    }
}
