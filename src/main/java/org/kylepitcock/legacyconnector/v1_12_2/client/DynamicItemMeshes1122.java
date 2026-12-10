package org.kylepitcock.legacyconnector.v1_12_2.client;

import java.util.Map;
import legacyconnector.v1_12_2.net.minecraftforge.client.model.ModelLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.ItemBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;

/** Resolve mesh definitions whose models are supplied dynamically during ModelBakeEvent. */
final class DynamicItemMeshes1122 {
    private static final ThreadLocal<java.util.Set<View>> RESOLVING = ThreadLocal.withInitial(
            () -> java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()));

    private DynamicItemMeshes1122() {}

    /** Mesh definitions first seen after a ModelBakeEvent: a later resource reload finds them registered already. */
    private static final java.util.Set<Object> FROM_BAKE = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    /** The mesh definitions that exist now; those added later were registered during the bake. */
    static java.util.Set<Object> registered() {
        java.util.Set<Object> out = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (var item : ItemBridge1122.modItems()) {
            var mesh = ModelLoader.mcc$mesh(item);
            if (mesh != null) out.add(mesh);
        }
        return out;
    }

    /** @param before the mesh definitions registered before ModelBakeEvent (the generated assets know only those) */
    static void wrap(Map<ModelResourceLocation, BakedModel> models, java.util.Set<Object> before, Map<String, BakedModel> putByName) {
        Map<String, BakedModel> named = new java.util.HashMap<>(putByName);
        for (var item : ItemBridge1122.modItems()) {
            var mesh = ModelLoader.mcc$mesh(item);
            // Variants declared with an earlier mesh already use the generated mesh-property model. Preserve that path. A mesh set in
            // ModelBakeEvent (IC2 registers its models, variants and meshes there) has only the models the event put.
            if (mesh == null || before.contains(mesh) && !FROM_BAKE.contains(mesh) && !ModelLoader.mcc$variantList(item).isEmpty()) continue;
            if (!before.contains(mesh)) FROM_BAKE.add(mesh);
            for (var modern : ItemBridge1122.variants(item).values()) {
                if (modern == null) continue;
                var key = ModelResourceLocation.inventory(BuiltInRegistries.ITEM.getKey(modern));
                var base = models.get(key);
                if (base != null && !(base instanceof View)) models.put(key, new View(base, mesh, named));
            }
        }
    }

    private static final class View extends BakedModelWrapper<BakedModel> {
        private final legacyconnector.v1_12_2.net.minecraft.client.renderer.ItemMeshDefinition mesh;
        private final ItemOverrides overrides = new ItemOverrides() {
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
                var resolving = RESOLVING.get();
                // A legacy mesh (or another model's override) can route back to this model.
                if (!resolving.add(View.this)) return originalModel;
                try {
                    var location = mesh.getModelLocation(Stacks1122.fromModern(stack));
                    if (location != null) {
                        var manager = Minecraft.getInstance().getModelManager();
                        var selected = select(location);
                        if (selected != null && selected != manager.getMissingModel() && selected != View.this && selected != originalModel) {
                            return selected.getOverrides().resolve(selected, stack, level, entity, seed);
                        }
                    }
                    return originalModel.getOverrides().resolve(originalModel, stack, level, entity, seed);
                } catch (RuntimeException | LinkageError e) {
                    RenderErrors1122.report("resolving a legacy item mesh", e);
                    return originalModel;
                } finally {
                    resolving.remove(View.this);
                    if (resolving.isEmpty()) RESOLVING.remove();
                }
            }
        };

        private final Map<String, BakedModel> named;

        View(BakedModel base, legacyconnector.v1_12_2.net.minecraft.client.renderer.ItemMeshDefinition mesh, Map<String, BakedModel> named) {
            super(base);
            this.mesh = mesh;
            this.named = named;
        }

        /**
         * The model a legacy location names: the one the mod put under it, else the modern location it stands for (a block state's
         * variant name, which a mesh of block items returns, is a {@code meta=N} state now).
         */
        private BakedModel select(legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelResourceLocation location) {
            BakedModel put = named.get(location.toString());
            if (put != null) return put;
            var manager = Minecraft.getInstance().getModelManager();
            var direct = manager.getModel(new ModelResourceLocation(location.mcc$modern(), location.getVariant()));
            if (direct != null && direct != manager.getMissingModel()) return direct;
            for (var modern : Models1122.modernLocations(location)) {
                var model = manager.getModel(modern);
                if (model != null && model != manager.getMissingModel()) return model;
            }
            return null;
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }
}
