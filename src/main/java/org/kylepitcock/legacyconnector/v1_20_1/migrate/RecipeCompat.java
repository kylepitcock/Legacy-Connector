package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Recipe calls of 1.20.1 code: recipes are matched against a {@code Container} there and against a {@code RecipeInput} here, and the recipe manager hands out
 * {@code RecipeHolder}s (a recipe plus its id) instead of recipes. (The overrides of a mod's own recipe classes are bridge methods, see
 * {@code mc-bridges.tsv}; {@link BridgeHelpers} converts the argument.)
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public final class RecipeCompat {
    private RecipeCompat() {}

    public static boolean matches(Recipe recipe, Container container, Level level) {
        return recipe.matches(BridgeHelpers.input(container), level);
    }

    public static ItemStack assemble(Recipe recipe, Container container, RegistryAccess access) {
        MigrateContext.remember(access);
        return recipe.assemble(BridgeHelpers.input(container), access);
    }

    public static ItemStack getResultItem(Recipe recipe, RegistryAccess access) {
        MigrateContext.remember(access);
        return recipe.getResultItem(access);
    }

    public static net.minecraft.core.NonNullList<ItemStack> getRemainingItems(Recipe recipe, Container container) {
        return recipe.getRemainingItems(BridgeHelpers.input(container));
    }

    public static Optional getRecipeFor(RecipeManager manager, RecipeType type, Container container, Level level) {
        Optional<RecipeHolder> found = manager.getRecipeFor(type, BridgeHelpers.input(container), level);
        return found.map(RecipeHolder::value);
    }

    public static List getRecipesFor(RecipeManager manager, RecipeType type, Container container, Level level) {
        List<RecipeHolder> found = manager.getRecipesFor(type, BridgeHelpers.input(container), level);
        return found.stream().map(RecipeHolder::value).toList();
    }

    /** {@code getAllRecipesFor(type)}: 1.21.1 lists {@code RecipeHolder}s, 1.20.1 listed the recipes (the erased list type is the same: a cast failed in the mod). */
    public static List getAllRecipesFor(RecipeManager manager, RecipeType type) {
        List<RecipeHolder> found = manager.getAllRecipesFor(type);
        return found.stream().map(RecipeHolder::value).toList();
    }

    /** {@code getRecipes()}: 1.20.1 listed the recipes, 1.21.1 lists {@code RecipeHolder}s (same erased type: the cast fails in the mod). */
    public static java.util.Collection<Recipe<?>> getRecipes(RecipeManager manager) {
        return manager.getRecipes().stream().<Recipe<?>>map(RecipeHolder::value).toList();
    }

    /** {@code byKey(id)}: the recipe, not its holder. */
    public static Optional<Recipe<?>> byKey(RecipeManager manager, net.minecraft.resources.ResourceLocation id) {
        return manager.byKey(id).map(RecipeHolder::value);
    }

    /**
     * {@code replaceRecipes(recipes)}: a mod that filters or reorders the manager's recipes hands back recipes; each keeps the id of its existing holder,
     * a new one is asked for its own legacy {@code getId()}.
     */
    public static void replaceRecipes(RecipeManager manager, Iterable<Recipe<?>> recipes) {
        var existing = new java.util.IdentityHashMap<Recipe<?>, RecipeHolder<?>>();
        for (RecipeHolder<?> holder : manager.getRecipes()) existing.put(holder.value(), holder);
        var replacement = new java.util.ArrayList<RecipeHolder<?>>();
        for (Recipe<?> recipe : recipes) {
            RecipeHolder<?> holder = existing.get(recipe);
            if (holder == null) {
                net.minecraft.resources.ResourceLocation id = ownId(recipe);
                if (id == null) throw new IllegalArgumentException("Cannot replace recipes with an unregistered recipe without an id: " + recipe);
                holder = new RecipeHolder<>(id, recipe);
            }
            replacement.add(holder);
        }
        manager.replaceRecipes(replacement);
    }

    /** The id a 1.20.1 recipe class reports itself (its own {@code getId()} method, which 1.21.1's {@code Recipe} no longer declares). */
    private static net.minecraft.resources.ResourceLocation ownId(Recipe<?> recipe) {
        for (Class<?> c = recipe.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Method m = c.getDeclaredMethod("getId");
                if (!net.minecraft.resources.ResourceLocation.class.isAssignableFrom(m.getReturnType())) return null;
                m.setAccessible(true);
                return (net.minecraft.resources.ResourceLocation) m.invoke(recipe);
            } catch (NoSuchMethodException e) {
                // look in the superclass
            } catch (ReflectiveOperationException | RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    public static boolean contains(net.minecraft.stats.ServerRecipeBook book, Recipe recipe) {
        if (book == null || recipe == null) return false;
        net.minecraft.resources.ResourceLocation id = getId(recipe);
        return id != null && book.contains(id);
    }

    /** {@code Recipe.getId()}: recipes do not know their id in 1.21.1; it is found through the server's recipe manager (null for a recipe it does not hold). */
    public static net.minecraft.resources.ResourceLocation getId(net.minecraft.world.item.crafting.Recipe<?> recipe) {
        net.minecraft.server.MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            for (net.minecraft.world.item.crafting.RecipeHolder<?> h : server.getRecipeManager().getRecipes()) if (h.value() == recipe) return h.id();
        }
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) { net.minecraft.resources.ResourceLocation id = ClientIds.find(recipe); return id != null ? id : UNKNOWN_ID; }
        return null;
    }

    /** The client's own recipe manager (a mod's info book reads recipes on the render thread, before or without an integrated server being current). */
    private static final class ClientIds {
        static net.minecraft.resources.ResourceLocation find(net.minecraft.world.item.crafting.Recipe<?> recipe) {
            net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
            if (level == null) return null;
            for (net.minecraft.world.item.crafting.RecipeHolder<?> h : level.getRecipeManager().getRecipes()) if (h.value() == recipe) return h.id();
            return null;
        }
    }

    // ---- recipe serializers: 1.20.1 JSON / FriendlyByteBuf form bridged to the codec pair of 1.21.1 -------------------------------

    private static final net.minecraft.resources.ResourceLocation UNKNOWN_ID = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("legacyconnector", "unknown");

    private static java.lang.reflect.Method legacy(Object serializer, String name, Class<?>... params) {
        try {
            var m = serializer.getClass().getMethod(name, params);
            // a default method of a mod's own interface (Mantle's LoggingRecipeSerializer.fromNetwork) is the mod's legacy method too; one of the game's interfaces is not
            Class<?> owner = m.getDeclaringClass();
            return owner.isInterface() && (owner.getName().startsWith("net.minecraft.") || owner.getName().startsWith("net.neoforged.")) ? null : m;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static Object invoke(java.lang.reflect.Method m, Object target, Object... args) {
        try {
            return m.invoke(target, args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Forge's {@code fromJson(id, json, IContext)}: a serializer that overrides this one (it reads tags through the context) leaves the two-argument method a stub
     * that returns null, because Forge only ever called the three-argument one.
     */
    private static java.lang.reflect.Method legacyWithContext(Object serializer) {
        return legacy(serializer, "fromJson", net.minecraft.resources.ResourceLocation.class, com.google.gson.JsonObject.class, net.neoforged.neoforge.common.conditions.ICondition.IContext.class);
    }

    /** {@code RecipeSerializer.fromJson(id, json)} on any serializer: the mod's legacy method, or the codec of a modern serializer. */
    public static Recipe fromJson(net.minecraft.world.item.crafting.RecipeSerializer serializer, net.minecraft.resources.ResourceLocation id, com.google.gson.JsonObject json) {
        var withContext = legacyWithContext(serializer);
        if (withContext != null) return (Recipe) invoke(withContext, serializer, id, json, net.neoforged.neoforge.common.conditions.ICondition.IContext.EMPTY);
        var m = legacy(serializer, "fromJson", net.minecraft.resources.ResourceLocation.class, com.google.gson.JsonObject.class);
        if (m != null) return (Recipe) invoke(m, serializer, id, json);
        com.mojang.serialization.DataResult<Object> r = serializer.codec().codec().parse(com.mojang.serialization.JsonOps.INSTANCE, json);
        return (Recipe) r.getOrThrow(msg -> new com.google.gson.JsonParseException(String.valueOf(msg)));
    }

    /** {@code RecipeSerializer.fromNetwork(id, buf)}. */
    public static Recipe fromNetwork(net.minecraft.world.item.crafting.RecipeSerializer serializer, net.minecraft.resources.ResourceLocation id, net.minecraft.network.FriendlyByteBuf buf) {
        var m = legacy(serializer, "fromNetwork", net.minecraft.resources.ResourceLocation.class, net.minecraft.network.FriendlyByteBuf.class);
        if (m != null) return (Recipe) invoke(m, serializer, id, buf);
        return (Recipe) serializer.streamCodec().decode((net.minecraft.network.RegistryFriendlyByteBuf) buf);
    }

    /** {@code RecipeSerializer.toNetwork(buf, recipe)}. */
    public static void toNetwork(net.minecraft.world.item.crafting.RecipeSerializer serializer, net.minecraft.network.FriendlyByteBuf buf, Recipe recipe) {
        var m = legacy(serializer, "toNetwork", net.minecraft.network.FriendlyByteBuf.class, Recipe.class);
        if (m != null) {
            invoke(m, serializer, buf, recipe);
            return;
        }
        serializer.streamCodec().encode((net.minecraft.network.RegistryFriendlyByteBuf) buf, recipe);
    }

    /** {@code codec()} of a class that declares the legacy serializer methods (added by the translator): the JSON form read through {@code JsonOps}. */
    public static com.mojang.serialization.MapCodec codec(Object serializer) {
        var m = legacy(serializer, "fromJson", net.minecraft.resources.ResourceLocation.class, com.google.gson.JsonObject.class);
        var withContext = legacyWithContext(serializer);
        return new com.mojang.serialization.MapCodec<Recipe>() {
            @Override
            public <T> java.util.stream.Stream<T> keys(com.mojang.serialization.DynamicOps<T> ops) {
                return java.util.stream.Stream.empty();
            }

            @Override
            public <T> com.mojang.serialization.DataResult<Recipe> decode(com.mojang.serialization.DynamicOps<T> ops, com.mojang.serialization.MapLike<T> input) {
                if (m == null && withContext == null) return com.mojang.serialization.DataResult.error(() -> "The recipe serializer has no fromJson");
                try {
                    com.google.gson.JsonObject obj = new com.google.gson.JsonObject();
                    input.entries().forEach(p -> {
                        String k = ops.getStringValue(p.getFirst()).result().orElse(null);
                        if (k != null) obj.add(k, ops.convertTo(com.mojang.serialization.JsonOps.INSTANCE, p.getSecond()));
                    });
                    Recipe made;
                    if (withContext != null) {
                        // the reload's own condition context (it knows the tags), when the ops carry it
                        var context = net.neoforged.neoforge.common.conditions.ConditionalOps.retrieveContext().decode(ops, input).result().orElse(net.neoforged.neoforge.common.conditions.ICondition.IContext.EMPTY);
                        made = (Recipe) invoke(withContext, serializer, UNKNOWN_ID, obj, context);
                    } else {
                        made = (Recipe) invoke(m, serializer, UNKNOWN_ID, obj);
                    }
                    // 1.20.1 skipped a recipe the serializer returned null for (a condition that does not hold); 1.21.1 would keep a holder of null and crash
                    return made == null ? com.mojang.serialization.DataResult.error(() -> "The recipe serializer returned no recipe") : com.mojang.serialization.DataResult.success(made);
                } catch (RuntimeException e) {
                    StackTraceElement top = e.getStackTrace().length > 0 ? e.getStackTrace()[0] : null;
                    return com.mojang.serialization.DataResult.error(() -> e.getMessage() != null ? e.getMessage() : e + (top == null ? "" : " at " + top));
                }
            }

            @Override
            public <T> com.mojang.serialization.RecordBuilder<T> encode(Recipe input, com.mojang.serialization.DynamicOps<T> ops, com.mojang.serialization.RecordBuilder<T> prefix) {
                return prefix.withErrorsFrom(com.mojang.serialization.DataResult.error(() -> "Legacy recipe serializers cannot write JSON"));
            }
        };
    }

    /** {@code streamCodec()}: the legacy {@code toNetwork} / {@code fromNetwork} pair over the registry-aware buffer. */
    public static net.minecraft.network.codec.StreamCodec streamCodec(Object serializer) {
        var to = legacy(serializer, "toNetwork", net.minecraft.network.FriendlyByteBuf.class, Recipe.class);
        var from = legacy(serializer, "fromNetwork", net.minecraft.resources.ResourceLocation.class, net.minecraft.network.FriendlyByteBuf.class);
        // a subclass of a vanilla serializer (SimpleCookingSerializer...) inherits its 1.20.1 toNetwork/fromNetwork, which 1.21.1's vanilla class no longer has:
        // the stream codec the vanilla superclass holds in a field does that job
        net.minecraft.network.codec.StreamCodec inherited = to == null || from == null ? inheritedField(serializer, net.minecraft.network.codec.StreamCodec.class) : null;
        return new net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, Recipe>() {
            @Override
            public Recipe decode(net.minecraft.network.RegistryFriendlyByteBuf buf) {
                if (from == null) return (Recipe) requireInherited(inherited, serializer).decode(buf);
                return (Recipe) invoke(from, serializer, UNKNOWN_ID, buf);
            }

            @Override
            public void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, Recipe recipe) {
                if (to != null) invoke(to, serializer, buf, recipe);
                else if (from != null && recipe instanceof net.minecraft.world.item.crafting.AbstractCookingRecipe cooking) cookingToNetwork(buf, cooking);
                else requireInherited(inherited, serializer).encode(buf, recipe);
            }
        };
    }

    /**
     * The 1.20.1 vanilla {@code SimpleCookingSerializer.toNetwork} (a mod's subclass inherited it, 1.21.1's class has none), which the subclass's own {@code fromNetwork}
     * reads back: group, category, ingredient, result, experience, cooking time.
     */
    private static void cookingToNetwork(net.minecraft.network.RegistryFriendlyByteBuf buf, net.minecraft.world.item.crafting.AbstractCookingRecipe r) {
        buf.writeUtf(r.getGroup());
        buf.writeEnum(r.category());
        MiscCompat.ingredientToNetwork(r.getIngredients().get(0), buf);
        MiscCompat.writeItem(buf, r.getResultItem(null));
        buf.writeFloat(r.getExperience());
        buf.writeVarInt(r.getCookingTime());
    }

    private static net.minecraft.network.codec.StreamCodec requireInherited(net.minecraft.network.codec.StreamCodec codec, Object serializer) {
        if (codec == null) throw new UnsupportedOperationException("The recipe serializer " + serializer.getClass().getName() + " has no toNetwork/fromNetwork and no inherited stream codec");
        return codec;
    }

    /** The value of the first field of the given type declared by a superclass of the serializer (the codecs a vanilla serializer holds), or null. */
    private static <T> T inheritedField(Object serializer, Class<T> type) {
        for (Class<?> c = serializer.getClass().getSuperclass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                if (!type.isAssignableFrom(f.getType()) || java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(serializer);
                    if (type.isInstance(v)) return type.cast(v);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // next field
                }
            }
        }
        return null;
    }
}
