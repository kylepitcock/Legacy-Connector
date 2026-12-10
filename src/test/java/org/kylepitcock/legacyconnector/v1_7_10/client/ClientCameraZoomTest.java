package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import legacyconnector.v1_7_10.net.minecraft.client.renderer.EntityRenderer;
import org.junit.jupiter.api.Test;

/** Verifies {@link ClientEvents1710#zoomedFov} and reflection access to {@link EntityRenderer#cameraZoom}/{@code camRoll}. */
class ClientCameraZoomTest {
    @Test
    void computesZoomedFovAndGuardsInvalidValues() {
        assertEquals(70.0D, ClientEvents1710.zoomedFov(70.0D, 1.0D), 1e-6D);
        assertEquals(38.58D, ClientEvents1710.zoomedFov(70.0D, 2.0D), 0.1D);
        assertEquals(70.0D, ClientEvents1710.zoomedFov(70.0D, 0.0D), 1e-6D);
        assertEquals(70.0D, ClientEvents1710.zoomedFov(70.0D, Double.NaN), 1e-6D);
    }

    @Test
    void appliesCustomCameraEntityFovMultiplierAndGuardsInvalidValues() {
        assertEquals(70.0D, ClientEvents1710.applyCameraEntityFov(70.0D, 1.0F), 1e-6D);
        assertEquals(17.5D, ClientEvents1710.applyCameraEntityFov(70.0D, 0.25F), 1e-6D);
        assertEquals(0.5D, ClientEvents1710.applyCameraEntityFov(10.0D, 0.02F), 1e-6D);
        assertEquals(70.0D, ClientEvents1710.applyCameraEntityFov(70.0D, 0.0F), 1e-6D);
        assertEquals(70.0D, ClientEvents1710.applyCameraEntityFov(70.0D, -1.0F), 1e-6D);
        assertEquals(70.0D, ClientEvents1710.applyCameraEntityFov(70.0D, Float.NaN), 1e-6D);
        assertEquals(70.0D, ClientEvents1710.applyCameraEntityFov(70.0D, Float.POSITIVE_INFINITY), 1e-6D);
    }

    @Test
    void setsCameraZoomAndRollFieldsViaReflection() throws Exception {
        EntityRenderer er = new EntityRenderer();
        EntityRenderer.class.getField("cameraZoom").set(er, Float.valueOf(4.0F));
        assertEquals(4.0D, er.cameraZoom, 1e-6D);

        EntityRenderer.class.getField("camRoll").set(er, 15.5F);
        EntityRenderer.class.getField("prevCamRoll").set(er, 12.5F);
        assertEquals(15.5F, er.camRoll, 1e-6F);
        assertEquals(12.5F, er.prevCamRoll, 1e-6F);
    }

    @Test
    void honorsNonDefaultThirdPersonDistanceWithoutSubclass() {
        assertEquals(4.0F, LegacyRendererOverrides.resolveThirdPersonDistance(4.0F, 4.0F, false), 1e-6F);
        assertEquals(12.0F, LegacyRendererOverrides.resolveThirdPersonDistance(4.0F, 12.0F, false), 1e-6F);
        assertEquals(8.0F, LegacyRendererOverrides.resolveThirdPersonDistance(4.0F, 8.0F, true), 1e-6F);
        assertEquals(4.0F, LegacyRendererOverrides.resolveThirdPersonDistance(4.0F, 0.0F, true), 1e-6F);
    }
}
