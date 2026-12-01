package org.kylepitcock.legacyconnector.v1_12_2.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.ClientRegistrations1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.entity.VanillaEntities1122;
import org.slf4j.LoggerFactory;

/**
 * A 1.12.2 mod that registers a renderer for a vanilla entity class ({@code RenderingRegistry.registerEntityRenderingHandler(EntityGuardian.class,
 * ...)}: Simplified Guardians' guardian model) replaced the vanilla renderer of that mob in 1.12. The modern equivalent is a renderer
 * registered for the vanilla entity type: this one draws the mob's legacy view with the mod's renderer and falls back to the vanilla renderer
 * (kept for culling, offsets and when the legacy renderer is missing or keeps failing). Only exact classes count, as in 1.12 (a renderer
 * for EntityGuardian does not replace the elder guardian's, which had its own vanilla renderer).
 */
public final class VanillaOverrideRenderer1122 extends LegacyEntityRenderer1122 {
    private final EntityRenderer<Entity> vanilla;

    private VanillaOverrideRenderer1122(EntityRendererProvider.Context context, EntityRenderer<Entity> vanilla) {
        super(context);
        this.vanilla = vanilla;
        this.shadowRadius = shadowOf(vanilla);
    }

    @Override
    public ResourceLocation getTextureLocation(Entity entity) {
        return vanilla.getTextureLocation(entity);
    }

    @Override
    public boolean shouldRender(Entity entity, Frustum frustum, double camX, double camY, double camZ) {
        return vanilla.shouldRender(entity, frustum, camX, camY, camZ);
    }

    @Override
    public Vec3 getRenderOffset(Entity entity, float partialTicks) {
        return vanilla.getRenderOffset(entity, partialTicks);
    }

    @Override
    public void render(Entity entity, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
        var view = EntityBridge1122.wrap(entity);
        // only the mod's own renderer: without one the manager answers the modern renderer, which is this one
        if (view != null && legacyconnector.v1_12_2.net.minecraft.client.renderer.entity.RenderManager.mcc$instance().mcc$hasRegistered(view.getClass())
                && drawLegacy(view, entity, partialTicks, pose, buffers, light)) {
            return;
        }
        vanilla.render(entity, yaw, partialTicks, pose, buffers, light);
    }

    /**
     * Registers the override for every vanilla type whose exact legacy class got a renderer from a 1.12.2 mod. Runs after the
     * mods' preInit (their client proxies register the renderers there); the vanilla provider is read before it is replaced.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        Map<EntityType<?>, EntityRendererProvider<?>> providers = providers();
        if (providers == null) return;
        int count = 0;
        for (Class<?> cls : ClientRegistrations1122.entityRenderers().keySet()) {
            if (!VanillaEntities1122.isVanilla(cls)) continue;
            EntityType<?> type = VanillaEntities1122.mcc$modernTypeOf(cls);
            EntityRendererProvider<Entity> vanillaProvider = type == null ? null : (EntityRendererProvider<Entity>) providers.get(type);
            if (vanillaProvider == null) continue;
            event.registerEntityRenderer((EntityType) type,
                    (EntityRendererProvider<Entity>) ctx -> new VanillaOverrideRenderer1122(ctx, vanillaProvider.create(ctx)));
            count++;
        }
        if (count > 0) LoggerFactory.getLogger("LegacyConnector/Render1122").info("1.12.2 renderers replacing vanilla entity renderers: {}", count);
    }

    @SuppressWarnings("unchecked")
    private static Map<EntityType<?>, EntityRendererProvider<?>> providers() {
        try {
            Field f = EntityRenderers.class.getDeclaredField("PROVIDERS");
            f.setAccessible(true);
            return (Map<EntityType<?>, EntityRendererProvider<?>>) f.get(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LoggerFactory.getLogger("LegacyConnector/Render1122").warn("Cannot read the vanilla entity renderers; 1.12.2 renderers of vanilla mobs are not used", e);
            return null;
        }
    }

    private static float shadowOf(EntityRenderer<?> renderer) {
        try {
            Field f = EntityRenderer.class.getDeclaredField("shadowRadius");
            f.setAccessible(true);
            return f.getFloat(renderer);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0.5F;
        }
    }
}
