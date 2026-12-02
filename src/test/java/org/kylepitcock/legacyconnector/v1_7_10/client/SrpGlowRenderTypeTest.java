package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SrpGlowRenderTypeTest {
    @BeforeAll
    static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void venkrolGlowUsesAlphaCutoutWhileOtherAdditiveTexturesKeepEyesType() {
        for (String stage : List.of("venkrol", "venkrolsii", "venkrolsiii", "venkrolsiv")) {
            RenderType renderType = selectModelRenderType(ResourceLocation.parse("srparasites:textures/entity/monster/" + stage + "_glow.png"));
            assertTrue(renderType.toString().contains("entity_cutout_no_cull"), renderType.toString());
        }

        RenderType otherGlow = selectModelRenderType(ResourceLocation.parse("fixture:textures/entity/monster/venkrolsiii_glow.png"));
        assertTrue(otherGlow.toString().contains("eyes"), otherGlow.toString());
    }

    private RenderType selectModelRenderType(ResourceLocation texture) {
        var selected = new ArrayList<RenderType>();
        MultiBufferSource buffers = type -> {
            selected.add(type);
            return null;
        };
        var pose = new PoseStack();
        RenderContext.beginWorld(pose, buffers, 0, OverlayTexture.NO_OVERLAY);
        try {
            RenderContext.bindTexture(texture);
            RenderContext.setBlend(true);
            RenderContext.setBlendFunc(1, 1);
            RenderContext.modelBuffer();
        } finally {
            RenderContext.end();
        }
        return selected.getLast();
    }
}
