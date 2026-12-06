package org.kylepitcock.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/** Alpha-tested depth-only GUI primitives need the fixed-function test after texture and vertex color. */
final class LegacyDepthMaskShader {
    private static volatile ShaderInstance shader;

    private LegacyDepthMaskShader() {}

    static void register(RegisterShadersEvent event) {
        shader = null; // A resource reload closes the previous program.
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath("legacyconnector", "depth_mask"), DefaultVertexFormat.NEW_ENTITY),
                    loaded -> shader = loaded);
        } catch (IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Render").warn("Could not load GUI depth mask shader", error);
        }
    }

    static boolean available() {
        return shader != null;
    }

    static ShaderInstance get() {
        ShaderInstance current = shader;
        return current != null ? current : GameRenderer.getRendertypeEntityCutoutNoCullShader();
    }
}
