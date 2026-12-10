package legacyconnector.v1_12_2.net.minecraftforge.client.model;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.IBakedModel;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureAtlasSprite;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.vertex.VertexFormat;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.common.model.IModelState;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.ClientRegistrations1122;

/**
 * Forge 1.12.2 model registry. Models come from the mods' custom loaders ({@link #registerLoader}) when one accepts the location;
 * every other location (json and blockstate models) is the model the game baked under it, whose {@link IModel#bake} returns that baked
 * model. Plain model locations asked for here are also given to the game as standalone models, so they are baked from the next resource
 * reload on.
 */
public class ModelLoaderRegistry {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Models1122");
    private static final Map<ResourceLocation, IModel> CACHE = new ConcurrentHashMap<>();
    private static final Set<ResourceLocation> REQUESTED = ConcurrentHashMap.newKeySet();
    /** Blockstate variants asked for here ({@code techguns:grenadelauncher_1#inventory}): some name a file no block or item owns (Assets1122.orphanModel). */
    private static final Set<ModelResourceLocation> REQUESTED_VARIANTS = ConcurrentHashMap.newKeySet();
    private static final IModel MISSING = new GameModel(null);

    public static void registerLoader(ICustomModelLoader loader) {
        if (loader == null) return;
        ClientRegistrations1122.addModelLoader(loader);
        try {
            if (legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft().getResourceManager()
                    instanceof legacyconnector.v1_12_2.net.minecraft.client.resources.IReloadableResourceManager manager) {
                manager.registerReloadListener(loader);
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.debug("Could not register the model loader {} for resource reloads: {}", loader.getClass().getName(), e.toString());
        }
    }

    public static boolean loaded(ResourceLocation location) {
        return CACHE.containsKey(location);
    }

    /** The custom loader that accepts a location, or null. */
    public static ICustomModelLoader mcc$loaderFor(ResourceLocation location) {
        for (Object o : ClientRegistrations1122.modelLoaders()) {
            if (!(o instanceof ICustomModelLoader loader)) continue;
            try {
                if (loader.accepts(location)) return loader;
            } catch (RuntimeException | LinkageError e) {
                LOG.debug("Model loader {} failed on {}: {}", loader.getClass().getName(), location, e.toString());
            }
        }
        return null;
    }

    public static IModel getModel(ResourceLocation location) throws Exception {
        // Legacy variant deserializers can qualify builtin/generated as a block model.
        // It is the same generated-item marker, not a models/block JSON file.
        if (!(location instanceof ModelResourceLocation) && "minecraft".equals(location.getNamespace())
                && "block/builtin/generated".equals(location.getPath())) {
            location = new ResourceLocation("minecraft", "builtin/generated");
        }
        IModel cached = CACHE.get(location);
        if (cached != null) return cached;
        // Forge showed custom loaders the actual location of a plain model name: the json under models/ (Tinkers' Construct reads item/parts/x.tmat
        // as models/item/parts/x.tmat.json)
        ResourceLocation actual = location instanceof ModelResourceLocation || location.getPath().startsWith("models/") || location.getPath().startsWith("builtin/")
                ? location : new ResourceLocation(location.getNamespace(), "models/" + location.getPath());
        ICustomModelLoader loader = mcc$loaderFor(actual);
        IModel model;
        if (loader == null && isForgeFluid(actual)) {
            // Forge's own loader of "forge:fluid" / "forge:block/fluid" (a blockstate's fluid layer: The Betweenlands' underwater reeds); the custom data
            // picks the fluid. It is not a mod loader, so without this the location became a json model that is not there: a cube of the missing texture.
            model = ModelFluid.WATER;
        } else if (loader != null) {
            model = loader.loadModel(actual);
            if (model == null) throw new LoaderException("Loader " + loader + " returned null for " + location);
        } else if (location instanceof ModelResourceLocation variant
                && (model = org.kylepitcock.legacyconnector.v1_12_2.client.OrphanVariants1122.loaderModel(variant)) != null) {
            // a blockstate variant whose model is one of a mod's loader
        } else {
            model = mcc$gameModel(location);
        }
        CACHE.put(location, model);
        return model;
    }

    /** The json (or blockstate) model the game bakes under a location, whether or not a custom loader accepts it. */
    static IModel mcc$gameModel(ResourceLocation location) {
        if (location instanceof ModelResourceLocation variant) {
            REQUESTED_VARIANTS.add(variant);
        } else {
            // custom loaders see "models/x", the game knows the model as "x"
            if (location.getPath().startsWith("models/")) location = new ResourceLocation(location.getNamespace(), location.getPath().substring("models/".length()));
            REQUESTED.add(location);
        }
        return new GameModel(location);
    }

    private static boolean isForgeFluid(ResourceLocation location) {
        if (!"forge".equals(location.getNamespace()) || location instanceof ModelResourceLocation) return false;
        String path = location.getPath();
        return path.equals("fluid") || path.equals("models/block/fluid") || path.equals("models/block/fluid.json") || path.equals("models/fluid");
    }

    public static IModel getModelOrMissing(ResourceLocation location) {
        try {
            return getModel(location);
        } catch (Exception e) {
            return getMissingModel();
        }
    }

    public static IModel getModelOrLogError(ResourceLocation location, String error) {
        try {
            return getModel(location);
        } catch (Exception e) {
            LOG.error(error, e);
            return getMissingModel();
        }
    }

    public static IModel getMissingModel() {
        return MISSING;
    }

    /**
     * Forge's animation state machine of an {@code asms/*.json} file. The clips are not played (legacy animated blocks keep their static
     * model, see AnimationTESR): the machine keeps its named state, starting at the file's {@code start} state and following
     * {@link IAnimationStateMachine#transition}s, and answers the identity pose with no events.
     */
    public static legacyconnector.v1_12_2.net.minecraftforge.common.model.animation.IAnimationStateMachine loadASM(ResourceLocation location,
            com.google.common.collect.ImmutableMap<String, legacyconnector.v1_12_2.net.minecraftforge.common.animation.ITimeValue> customParameters) {
        String start = "default";
        java.util.Set<String> states = new java.util.HashSet<>();
        try (java.io.Reader reader = new java.io.InputStreamReader(
                legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureUtil.open(location), java.nio.charset.StandardCharsets.UTF_8)) {
            var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            if (json.has("start")) start = json.get("start").getAsString();
            if (json.has("states")) for (var e : json.getAsJsonArray("states")) states.add(e.getAsString());
        } catch (java.io.IOException | RuntimeException e) {
            LOG.debug("Couldn't read animation state machine {}: {}", location, e.toString());
        }
        return new StaticStateMachine(start, states);
    }

    private static final class StaticStateMachine implements legacyconnector.v1_12_2.net.minecraftforge.common.model.animation.IAnimationStateMachine {
        private final java.util.Set<String> states;
        private String current;

        StaticStateMachine(String start, java.util.Set<String> states) {
            this.current = start;
            this.states = states;
        }

        @Override
        public org.apache.commons.lang3.tuple.Pair<IModelState, Iterable<legacyconnector.v1_12_2.net.minecraftforge.common.animation.Event>> apply(float time) {
            return org.apache.commons.lang3.tuple.Pair.of(legacyconnector.v1_12_2.net.minecraftforge.common.model.TRSRTransformation.identity(),
                    java.util.Collections.emptyList());
        }

        @Override
        public void transition(String newState) {
            if (!states.isEmpty() && !states.contains(newState)) throw new IllegalStateException("unknown state: " + newState);
            current = newState;
        }

        @Override
        public String currentState() {
            return current;
        }

        @Override
        public void shouldHandleSpecialEvents(boolean value) {
        }
    }

    /** Forgets loaded models (resources were reloaded). */
    public static void clearModelCache(legacyconnector.v1_12_2.net.minecraft.client.resources.IResourceManager manager) {
        CACHE.clear();
        org.kylepitcock.legacyconnector.v1_12_2.client.OrphanVariants1122.clear();
    }

    /** Plain model locations mods asked for, to be baked by the game as standalone models. */
    public static Set<ResourceLocation> mcc$requested() {
        return Set.copyOf(REQUESTED);
    }

    public static Set<ModelResourceLocation> mcc$requestedVariants() {
        return Set.copyOf(REQUESTED_VARIANTS);
    }

    /** The game's missing model, as a legacy baked model. */
    public static IBakedModel mcc$missingBaked() {
        return org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.legacy(net.minecraft.client.Minecraft.getInstance().getModelManager().getMissingModel());
    }

    /** The x and y degrees of a model rotation (its constants are named X{x}_Y{y}). */
    static int[] mcc$degrees(legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelRotation rotation) {
        String name = rotation.name();
        int y = name.indexOf("_Y");
        try {
            return new int[] {Integer.parseInt(name.substring(1, y)), Integer.parseInt(name.substring(y + 2))};
        } catch (RuntimeException e) {
            return new int[2];
        }
    }

    /** A model the game itself bakes (json model, blockstate variant). */
    private static final class GameModel implements IModel {
        private final ResourceLocation location;
        /** Texture variables a mod set with retexture (null: the json's own), and its uvlock. */
        private final com.google.common.collect.ImmutableMap<String, String> textures;
        private final boolean uvlock;

        GameModel(ResourceLocation location) {
            this(location, null, false);
        }

        private GameModel(ResourceLocation location, com.google.common.collect.ImmutableMap<String, String> textures, boolean uvlock) {
            this.location = location;
            this.textures = textures;
            this.uvlock = uvlock;
        }

        /** Whether this is a plain json model (a model location, not a blockstate variant), the kind retexture and a rotation apply to. */
        private boolean json() {
            return location != null && !(location instanceof ModelResourceLocation);
        }

        /**
         * Forge's retextured vanilla model: the json with its texture variables set (Techguns bakes its stairs and slabs from vanilla's
         * {@code block/stairs} and {@code block/half_slab} with its own textures; returned unchanged, every face kept the unresolved
         * {@code #side} and drew the missing texture).
         */
        @Override
        public IModel retexture(com.google.common.collect.ImmutableMap<String, String> newTextures) {
            if (!json() || newTextures == null || newTextures.isEmpty()) return this;
            java.util.Map<String, String> merged = new java.util.LinkedHashMap<>();
            if (textures != null) merged.putAll(textures);
            merged.putAll(newTextures);
            return new GameModel(location, com.google.common.collect.ImmutableMap.copyOf(merged), uvlock);
        }

        @Override
        public IModel uvlock(boolean value) {
            if (!json() || value == uvlock) return this;
            return new GameModel(location, textures, value);
        }

        /**
         * The textures a json model names (its own, then its parents', as Forge's wrapper of a vanilla model lists them; "#name" references to
         * other textures are not textures): mods take the first of a model's textures (Tinkers' Construct reads a pattern's base texture).
         */
        @Override
        public java.util.Collection<ResourceLocation> getTextures() {
            if (location == null || location instanceof ModelResourceLocation) return com.google.common.collect.ImmutableList.of();
            java.util.Set<ResourceLocation> out = new java.util.LinkedHashSet<>();
            if (textures != null) {
                for (String texture : textures.values()) {
                    if (texture != null && !texture.isEmpty() && !texture.startsWith("#")) {
                        try { out.add(new ResourceLocation(texture)); } catch (RuntimeException ignored) { }
                    }
                }
            }
            String path = location.getPath();
            readTextures(location.getNamespace(), path.startsWith("models/") ? path : "models/" + path, out, 0);
            return com.google.common.collect.ImmutableList.copyOf(out);
        }

        /**
         * The models a json model depends on, as Forge's wrapper of a vanilla model listed them: the models of its item overrides, then its
         * parent (not builtin/ ones). Mods walk these to find every texture an item can show (The Betweenlands registers its generated
         * corrosion sprites for the textures of the override models).
         */
        @Override
        public java.util.Collection<ResourceLocation> getDependencies() {
            if (location == null || location instanceof ModelResourceLocation) return com.google.common.collect.ImmutableList.of();
            String path = location.getPath();
            if (!path.startsWith("models/")) path = "models/" + path;
            java.util.Set<ResourceLocation> out = new java.util.LinkedHashSet<>();
            try {
                var resource = legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft().getResourceManager()
                        .getResource(new ResourceLocation(location.getNamespace(), path.endsWith(".json") ? path : path + ".json"));
                try (java.io.Reader reader = new java.io.InputStreamReader(resource.getInputStream(), java.nio.charset.StandardCharsets.UTF_8)) {
                    var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                    if (json.has("overrides") && json.get("overrides").isJsonArray()) {
                        for (var o : json.getAsJsonArray("overrides")) {
                            if (!o.isJsonObject() || !o.getAsJsonObject().has("model") || !o.getAsJsonObject().get("model").isJsonPrimitive()) continue;
                            ResourceLocation dep = new ResourceLocation(o.getAsJsonObject().get("model").getAsString());
                            if (!dep.equals(location)) out.add(dep);
                        }
                    }
                    if (json.has("parent") && json.get("parent").isJsonPrimitive()) {
                        String parent = json.get("parent").getAsString();
                        if (!parent.startsWith("builtin/") && !parent.startsWith("minecraft:builtin/")) out.add(new ResourceLocation(parent));
                    }
                }
            } catch (java.io.IOException | RuntimeException e) {
                // a missing or unreadable model has no dependencies
            }
            return com.google.common.collect.ImmutableList.copyOf(out);
        }

        private static void readTextures(String namespace, String path, java.util.Set<ResourceLocation> out, int depth) {
            if (depth > 12) return;
            try {
                var resource = legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft().getResourceManager()
                        .getResource(new ResourceLocation(namespace, path.endsWith(".json") ? path : path + ".json"));
                try (java.io.Reader reader = new java.io.InputStreamReader(resource.getInputStream(), java.nio.charset.StandardCharsets.UTF_8)) {
                    var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                    if (json.has("textures") && json.get("textures").isJsonObject()) {
                        for (var e : json.getAsJsonObject("textures").entrySet()) {
                            if (!e.getValue().isJsonPrimitive()) continue;
                            String texture = e.getValue().getAsString();
                            if (!texture.startsWith("#")) out.add(new ResourceLocation(texture));
                        }
                    }
                    if (json.has("parent") && json.get("parent").isJsonPrimitive()) {
                        String parent = json.get("parent").getAsString();
                        if (!parent.startsWith("builtin/")) {
                            ResourceLocation p = new ResourceLocation(parent);
                            readTextures(p.getNamespace(), p.getPath().startsWith("models/") ? p.getPath() : "models/" + p.getPath(), out, depth + 1);
                        }
                    }
                }
            } catch (java.io.IOException | RuntimeException e) {
                // a missing or unreadable model has no textures
            }
        }

        @Override
        public IBakedModel bake(IModelState state, VertexFormat format, Function<ResourceLocation, TextureAtlasSprite> bakedTextureGetter) {
            // a mod asking for a model in init (Dawn of Time bakes its custom models there): the game's model manager does not exist yet
            var mc = net.minecraft.client.Minecraft.getInstance();
            // a rotation (a blockstate variant's x/y as the model state) or retextured variables: the json baked again with them
            legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelRotation rotation =
                    state instanceof legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelRotation r ? r : null;
            boolean rotated = rotation != null && rotation != legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelRotation.X0_Y0;
            if (json() && (textures != null || uvlock || rotated)) {
                var getter = bakedTextureGetter != null ? bakedTextureGetter : ModelLoader.defaultTextureGetter();
                int[] xy = rotation == null ? new int[2] : mcc$degrees(rotation);
                java.util.function.Supplier<IBakedModel> custom = () -> {
                    IBakedModel own = org.kylepitcock.legacyconnector.v1_12_2.client.JsonBake1122.bake(location.mcc$modern(), textures, xy[0], xy[1], uvlock, getter);
                    return own != null ? own : bakeNow();
                };
                if (mc == null || mc.getModelManager() == null) return new LazyBaked(custom);
                return custom.get();
            }
            if (mc == null || mc.getModelManager() == null) return new LazyBaked(() -> bakeVariant(state, format, bakedTextureGetter));
            // a texture getter of the mod's own (EnderIO's paint registry gives every texture of a wall model the paint block's sprite): the game's
            // baked model has the textures of its json, so the json is baked again with the getter's sprites
            if (location != null && !(location instanceof ModelResourceLocation) && bakedTextureGetter != null && !(bakedTextureGetter instanceof ModelLoader.DefaultTextureGetter)) {
                IBakedModel own = org.kylepitcock.legacyconnector.v1_12_2.client.JsonBake1122.bake(location.mcc$modern(), bakedTextureGetter);
                if (own != null) return own;
            }
            return bakeVariant(state, format, bakedTextureGetter);
        }

        /**
         * {@link #bakeNow}, and for a blockstate variant the game has no model of whose model is an OBJ file, that file baked by the OBJ loader with
         * the caller's texture getter (OrphanVariants1122.bakeObj).
         */
        private IBakedModel bakeVariant(IModelState state, VertexFormat format, Function<ResourceLocation, TextureAtlasSprite> getter) {
            IBakedModel now = bakeNow();
            if (location instanceof ModelResourceLocation mrl && (now == null
                    || org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.modern(now) == org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.missingModern())) {
                IBakedModel obj = org.kylepitcock.legacyconnector.v1_12_2.client.OrphanVariants1122.bakeObj(mrl, state, format, getter);
                if (obj != null) return obj;
            }
            return now;
        }

        private IBakedModel bakeNow() {
            if (location == null) return mcc$missingBaked();
            if (location instanceof ModelResourceLocation mrl) {
                var baking = org.kylepitcock.legacyconnector.v1_12_2.client.CustomModels1122.baking();
                if (baking != null) {
                    for (var modern : org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.modernLocations(mrl)) {
                        var found = baking.get(modern);
                        if (found != null) return org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.legacy(found);
                    }
                }
                var game = org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.legacyModel(mrl);
                if (game == org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.legacy(org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.missingModern())) {
                    // no game model under that name: a blockstate file no block owns (Botania's special flowers), baked from the mod's own json
                    var own = org.kylepitcock.legacyconnector.v1_12_2.client.OrphanVariants1122.bake(mrl);
                    if (own != null) return own;
                }
                return game;
            }
            var key = net.minecraft.client.resources.model.ModelResourceLocation.standalone(location.mcc$modern());
            var baking = org.kylepitcock.legacyconnector.v1_12_2.client.CustomModels1122.baking();
            var modern = baking != null ? baking.get(key) : null;
            if (modern == null) modern = net.minecraft.client.Minecraft.getInstance().getModelManager().getModel(key);
            if (modern == null) modern = org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.missingModern();
            return org.kylepitcock.legacyconnector.v1_12_2.client.Models1122.legacy(modern);
        }
    }

    /** A baked model that is looked up when first used (the game bakes its models after the mods' init). */
    private static final class LazyBaked implements IBakedModel {
        private final java.util.function.Supplier<IBakedModel> source;
        private IBakedModel target;

        LazyBaked(java.util.function.Supplier<IBakedModel> source) {
            this.source = source;
        }

        private IBakedModel get() {
            if (target == null) target = source.get();
            return target;
        }

        @Override
        public java.util.List<legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.BakedQuad> getQuads(
                legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state, legacyconnector.v1_12_2.net.minecraft.util.EnumFacing side, long rand) {
            return get().getQuads(state, side, rand);
        }

        @Override
        public boolean isAmbientOcclusion() {
            return get().isAmbientOcclusion();
        }

        @Override
        public boolean isGui3d() {
            return get().isGui3d();
        }

        @Override
        public boolean isBuiltInRenderer() {
            return get().isBuiltInRenderer();
        }

        @Override
        public TextureAtlasSprite getParticleTexture() {
            return get().getParticleTexture();
        }

        @Override
        public legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ItemOverrideList getOverrides() {
            return get().getOverrides();
        }

        @Override
        public legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ItemCameraTransforms getItemCameraTransforms() {
            return get().getItemCameraTransforms();
        }
    }

    public static class LoaderException extends Exception {
        public LoaderException(String message) {
            super(message);
        }

        public LoaderException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
