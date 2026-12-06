package org.kylepitcock.legacyconnector.v1_12_2.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverride;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.BakedModelWrapper;

/**
 * An item json whose parent a mod's model loader makes ("parent": "mod:item/internal/shield$from_item(...)"): the loader model is drawn, but the
 * json keeps what it says itself, as a json child of any model does: its {@code display} transforms and its {@code overrides} (a shield's
 * blocking pose is both, The Betweenlands).
 */
final class LoaderChildModel1122 extends BakedModelWrapper<BakedModel> {
    /** One override: the predicates of the json and the model drawn when all of them hold (in a slot a ModelBakeEvent may replace it in). */
    private record Choice(ItemOverride override, BakedModel[] model) {}

    /**
     * The override models of this bake by the registry key 1.12 looked an override up at: the override's model location as an inventory variant
     * ({@code mod:item/name_blocking#inventory}). A mod's ModelBakeEvent finds and replaces them there (a loader that only makes the real model
     * for that key left the override drawing its empty stand-in).
     */
    private static final java.util.Map<String, BakedModel[]> OVERRIDES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Forgets the override models of the last bake (called before a bake). */
    static void clearOverrides() {
        OVERRIDES.clear();
    }

    /** The registry keys of this bake's override models. */
    static java.util.Set<String> overrideRegistryKeys() {
        return OVERRIDES.keySet();
    }

    /** The slot of the override model of a registry key, or null when no override has that key. */
    static BakedModel[] overrideSlot(String registryKey) {
        return registryKey == null ? null : OVERRIDES.get(registryKey);
    }

    private final ItemTransforms own;
    private final JsonObject display;
    private final List<Choice> choices;

    private LoaderChildModel1122(BakedModel base, ItemTransforms own, JsonObject display, List<Choice> choices) {
        super(base);
        this.own = own;
        this.display = display;
        this.choices = choices;
    }

    /** The json of a legacy item model location that has a loader-made parent, or null. */
    static JsonObject childJson(ResourceLocation location) {
        try {
            String path = location.getPath();
            var resource = legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft().getResourceManager()
                    .getResource(new ResourceLocation(location.getNamespace(), path.endsWith(".json") ? path : path + ".json"));
            try (java.io.Reader reader = new java.io.InputStreamReader(resource.getInputStream(), java.nio.charset.StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                return json.has("legacyconnector:legacy_parent") ? json : null;
            }
        } catch (java.io.IOException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The legacy item keys ({@code mod:name#inventory}) of the models the overrides of a json name. */
    static List<String> overrideKeys(JsonObject json) {
        List<String> out = new ArrayList<>();
        for (ItemOverride o : parse(json).getOverrides()) {
            String key = key(o);
            if (key != null) out.add(key);
        }
        return out;
    }

    private static String key(ItemOverride o) {
        var model = o.getModel();
        return model.getPath().startsWith("item/") ? model.getNamespace() + ":" + model.getPath().substring(5) + "#inventory" : null;
    }

    private static BlockModel parse(JsonObject json) {
        JsonObject copy = new JsonObject();
        if (json.has("display")) copy.add("display", json.get("display"));
        if (json.has("overrides")) copy.add("overrides", json.get("overrides"));
        try {
            return BlockModel.fromString(copy.toString());
        } catch (RuntimeException e) {
            return BlockModel.fromString("{}");
        }
    }

    /**
     * The loader model {@code base} with what the child json adds. {@code overrideModel} gives the finished model of an override's item key, or
     * null when there is none (that override is then not applied).
     */
    static BakedModel wrap(BakedModel base, JsonObject json, java.util.function.Function<String, BakedModel> overrideModel) {
        // a built-in item renderer is found by the model's own class
        if (json == null || base.isCustomRenderer() || !json.has("display") && !json.has("overrides")) return base;
        BlockModel parsed = parse(json);
        List<Choice> choices = new ArrayList<>();
        for (ItemOverride o : parsed.getOverrides()) {
            String key = key(o);
            BakedModel model = key == null ? null : overrideModel.apply(key);
            if (model == null) continue;
            BakedModel[] slot = OVERRIDES.computeIfAbsent(o.getModel() + "#inventory", k -> new BakedModel[1]);
            slot[0] = model;
            choices.add(new Choice(o, slot));
        }
        JsonObject display = json.has("display") && json.get("display").isJsonObject() ? json.getAsJsonObject("display") : new JsonObject();
        return new LoaderChildModel1122(base, parsed.getTransforms(), display, choices);
    }

    private boolean declares(ItemDisplayContext context) {
        String name = context.getSerializedName();
        // a json that gives only the right hand also places the left one
        return display.has(name) || name.endsWith("_lefthand") && display.has(name.replace("_lefthand", "_righthand"));
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemTransforms getTransforms() {
        return display.size() > 0 ? own : originalModel.getTransforms();
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
        if (declares(context)) {
            own.getTransform(context).apply(leftHand, pose);
            return this;
        }
        BakedModel chosen = originalModel.applyTransform(context, pose, leftHand);
        return chosen == originalModel ? this : chosen;
    }

    @Override
    public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        return List.of(this);
    }

    @Override
    public ItemOverrides getOverrides() {
        if (choices.isEmpty()) return originalModel.getOverrides();
        return new ItemOverrides() {
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
                // as vanilla: the last override whose predicates all hold wins
                for (int i = choices.size() - 1; i >= 0; i--) {
                    if (holds(choices.get(i).override(), stack, level, entity, seed)) return choices.get(i).model()[0];
                }
                BakedModel resolved = originalModel.getOverrides().resolve(originalModel, stack, level, entity, seed);
                return resolved == null || resolved == originalModel ? model : resolved;
            }
        };
    }

    private static boolean holds(ItemOverride override, ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
        return override.getPredicates().allMatch(p -> {
            var property = ItemProperties.getProperty(stack, p.getProperty());
            return property != null && property.call(stack, level, entity, seed) >= p.getValue();
        });
    }
}
