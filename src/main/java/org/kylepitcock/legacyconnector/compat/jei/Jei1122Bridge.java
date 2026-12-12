package org.kylepitcock.legacyconnector.compat.jei;

import org.kylepitcock.legacyconnector.v1_12_2.bridge.ItemBridge1122;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.mezz.jei.api.IModPlugin;
import legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawable;
import legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawableAnimated;
import legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawableStatic;
import legacyconnector.v1_12_2.mezz.jei.api.gui.ITickTimer;
import legacyconnector.v1_12_2.mezz.jei.api.ingredients.VanillaTypes;
import legacyconnector.v1_12_2.mezz.jei.api.recipe.IIngredientType;
import legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeCategory;
import legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeWrapper;
import legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeWrapperFactory;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.FluidBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;
import org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext;

/**
 * JEI 4 (Minecraft 1.12.2) -> modern JEI. JEI found 1.12 plugins by their {@code @JEIPlugin} annotation and asked them for categories, recipes,
 * catalysts and click areas; this plugin does the same with the legacy plugins and gives the modern JEI what they registered: each legacy
 * category becomes a modern one that draws as the legacy one did (its background, {@code drawExtras}, the wrapper's {@code drawInfo}, the
 * legacy drawables, all through the legacy GUI drawing) with the slots the category's {@code setRecipe} laid out. Catalysts, recipe click
 * areas of the mod's GUIs, ingredient info, extra GUI areas and hidden ingredients follow.
 * Not bridged: recipes a legacy plugin adds to the vanilla categories (the layer converts the mods' crafting recipes itself), recipe transfer,
 * ingredient types of the mods' own.
 */
@JeiPlugin
public final class Jei1122Bridge implements mezz.jei.api.IModPlugin {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/JEI1122");
    private static final java.util.Set<Class<?>> FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final List<IModPlugin> plugins = new ArrayList<>();
    private boolean loaded;
    private final List<Category> categories = new ArrayList<>();
    private final Registry registry = new Registry();
    /** The bridge JEI created, for the legacy runtime's recipe lookups. */
    static volatile Jei1122Bridge current;

    public Jei1122Bridge() {
        current = this;
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("legacyconnector", "jei1122_bridge");
    }

    private void loadPlugins() {
        if (loaded) return;
        loaded = true;
        java.util.Set<String> names = new java.util.LinkedHashSet<>();
        try {
            for (var data : legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.ASMDataTable.mcc$get().getAll("mezz.jei.api.JEIPlugin")) names.add(data.getClassName());
        } catch (RuntimeException | LinkageError e) {
            LOG.debug("No 1.12.2 annotation table: {}", e.toString());
            return;
        }
        for (String name : names) {
            try {
                Class<?> c = Class.forName(name, true, Thread.currentThread().getContextClassLoader());
                if (!IModPlugin.class.isAssignableFrom(c)) continue;
                var ctor = c.getDeclaredConstructor();
                ctor.setAccessible(true);
                plugins.add((IModPlugin) ctor.newInstance());
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                LOG.warn("1.12.2 JEI plugin {} could not be created: {}", name, e.toString());
            }
        }
        if (!plugins.isEmpty()) LOG.info("1.12.2 JEI plugins: {}", plugins.stream().map(p -> p.getClass().getName()).toList());
    }

    /** The registration of a mod's own ingredient types, under both names JEI 4 gave it. */
    private static final class ModIngredients implements legacyconnector.v1_12_2.mezz.jei.api.IModIngredientRegistration,
            legacyconnector.v1_12_2.mezz.jei.api.ingredients.IModIngredientRegistration {
        @Override
        public legacyconnector.v1_12_2.mezz.jei.api.IJeiHelpers getJeiHelpers() {
            return Helpers.INSTANCE;
        }

        @Override
        public <V> void register(IIngredientType<V> type, java.util.Collection<V> all,
                legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientHelper<V> helper,
                legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRenderer<V> renderer) {
            if (type != null) Helpers.MOD_INGREDIENTS.put(type.getIngredientClass(), new Object[] {helper, renderer, all});
        }
    }

    List<Jei1122Transfer.Entry> transfers() {
        return registry.transfers;
    }

    /** What the legacy plugins told JEI 4 about item subtypes, given to the modern JEI for the modern items of each legacy item. */
    static final class Subtypes implements legacyconnector.v1_12_2.mezz.jei.api.ISubtypeRegistry {
        private final Map<legacyconnector.v1_12_2.net.minecraft.item.Item, ISubtypeInterpreter> interpreters = new java.util.LinkedHashMap<>();

        @Override
        public synchronized void useNbtForSubtypes(legacyconnector.v1_12_2.net.minecraft.item.Item... items) {
            if (items == null) return;
            for (var item : items) {
                registerSubtypeInterpreter(item, stack -> stack.hasTagCompound() ? stack.getTagCompound().toString() : ISubtypeInterpreter.NONE);
            }
        }

        @Override
        public synchronized void registerSubtypeInterpreter(legacyconnector.v1_12_2.net.minecraft.item.Item item, ISubtypeInterpreter interpreter) {
            if (item != null && interpreter != null) interpreters.put(item, interpreter);
        }

        @Override
        public synchronized ISubtypeInterpreter getSubtypeInterpreter(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
            return stack == null || stack.isEmpty() ? null : interpreters.get(stack.getItem());
        }

        @Override
        public String getSubtypeInfo(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
            var interpreter = getSubtypeInterpreter(stack);
            if (interpreter == null) return ISubtypeInterpreter.NONE;
            try {
                String info = interpreter.apply(stack);
                return info == null ? ISubtypeInterpreter.NONE : info;
            } catch (RuntimeException | LinkageError e) {
                return ISubtypeInterpreter.NONE;
            }
        }

        @Override
        public boolean hasSubtypeInterpreter(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
            return getSubtypeInterpreter(stack) != null;
        }

        synchronized void apply(mezz.jei.api.registration.ISubtypeRegistration registration) {
            for (var item : interpreters.keySet()) {
                java.util.Set<net.minecraft.world.item.Item> modern = new java.util.LinkedHashSet<>();
                try {
                    var base = ItemBridge1122.modern(item, 0);
                    if (base != null) modern.add(base);
                    for (int meta : ItemBridge1122.subtypeMetas(item)) {
                        var m = ItemBridge1122.modern(item, meta);
                        if (m != null) modern.add(m);
                    }
                    for (var m : modern) {
                        registration.registerSubtypeInterpreter(m, (stack, context) -> getSubtypeInfo(Stacks1122.fromModern(stack)));
                    }
                } catch (RuntimeException | LinkageError e) {
                    LOG.debug("No JEI subtypes for {}: {}", item, e.toString());
                }
            }
        }
    }

    private static void guard(IModPlugin plugin, String what, Runnable run) {
        watched("plugin " + plugin.getClass().getName() + ": " + what, () -> {
            try {
                run.run();
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("1.12.2 JEI plugin {} failed in {}", plugin.getClass().getName(), what, e);
            }
        });
    }

    /** Names a step that stalls JEI's start (an endless or very slow loop over a mod's own recipes) while it is still running. */
    private static void watched(String what, Runnable run) {
        Thread caller = Thread.currentThread();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.CompletableFuture.delayedExecutor(10, java.util.concurrent.TimeUnit.SECONDS).execute(() -> {
            if (done.get()) return;
            LOG.warn("1.12.2 JEI {} has been running for 10 seconds, at:{}", what,
                    java.util.Arrays.stream(caller.getStackTrace()).limit(25).map(f -> "\n    at " + f).collect(java.util.stream.Collectors.joining()));
        });
        long start = System.nanoTime();
        try {
            run.run();
        } finally {
            done.set(true);
            long ms = (System.nanoTime() - start) / 1_000_000;
            if (ms > 2000) LOG.info("1.12.2 JEI {} took {} ms", what, ms);
        }
    }

    @Override
    public void registerItemSubtypes(mezz.jei.api.registration.ISubtypeRegistration registration) {
        loadPlugins();
        // the layer gives every legacy item its subtype interpreter (LegacyConnectorJeiPlugin); a 1.12.2 subtype is a modern item of its own
        for (IModPlugin p : plugins) guard(p, "registerItemSubtypes", () -> p.registerItemSubtypes(Helpers.SUBTYPES));
        Helpers.SUBTYPES.apply(registration);
    }

    @Override
    public void registerIngredients(mezz.jei.api.registration.IModIngredientRegistration registration) {
        loadPlugins();
        Helpers.MOD_INGREDIENTS.clear();
        ModIngredientTypes.clear();
        for (IModPlugin p : plugins) {
            guard(p, "registerIngredients", () -> {
                var modIngredients = new ModIngredients();
                p.registerIngredients((legacyconnector.v1_12_2.mezz.jei.api.IModIngredientRegistration) modIngredients);
                p.registerIngredients((legacyconnector.v1_12_2.mezz.jei.api.ingredients.IModIngredientRegistration) modIngredients);
            });
        }
        for (var e : Helpers.MOD_INGREDIENTS.entrySet()) registerModType(registration, e.getKey(), e.getValue());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerModType(mezz.jei.api.registration.IModIngredientRegistration registration, Class<?> cls, Object[] o) {
        if (o[0] == null || o[1] == null) return;
        ModIngredientTypes.register(registration, cls, (legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientHelper) o[0],
                (legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRenderer) o[1], (java.util.Collection) o[2]);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        loadPlugins();
        categories.clear();
        registry.clear();
        Helpers.modernGui = registration.getJeiHelpers().getGuiHelper();
        List<IRecipeCategory<?>> legacy = new ArrayList<>();
        for (IModPlugin p : plugins) {

            guard(p, "registerCategories", () -> p.registerCategories(new legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeCategoryRegistration() {
                @Override
                public void addRecipeCategories(IRecipeCategory<?>... recipeCategories) {
                    for (var c : recipeCategories) if (c != null) legacy.add(c);
                }

                @Override
                public legacyconnector.v1_12_2.mezz.jei.api.IJeiHelpers getJeiHelpers() {
                    return Helpers.INSTANCE;
                }
            }));
        }
        // JEI asks for catalysts before recipes; JEI 4 had both from register(), so it runs now
        for (IModPlugin p : plugins) guard(p, "register", () -> p.register(registry));
        legacy.addAll(registry.extraCategories);
        registry.resolvePending();
        java.util.Set<String> paths = new java.util.HashSet<>();
        for (IRecipeCategory<?> c : legacy) {
            try {
                String uid = c.getUid();
                String ns = sanitize(c.getModName() == null || c.getModName().isBlank() ? "legacy" : c.getModName());
                String path = sanitize(uid);
                if (!paths.add(ns + ":" + path)) continue;
                @SuppressWarnings("unchecked")
                var cat = (IRecipeCategory<IRecipeWrapper>) c;
                categories.add(new Category(cat, RecipeType.create(ns, path, Recipe.class), uid));
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("1.12.2 JEI category {} could not be added: {}", c.getClass().getName(), e.toString());
            }
        }
        for (Category c : categories) watched("recipes of category " + c.uid, () -> c.recipes.addAll(wrappers(c)));
        for (Category c : categories) c.icon = icon(c, registration.getJeiHelpers().getGuiHelper());
        if (!categories.isEmpty()) {
            registration.addRecipeCategories(categories.toArray(new mezz.jei.api.recipe.category.IRecipeCategory[0]));
            LOG.info("1.12.2 JEI categories: {}", categories.stream().map(c -> c.uid + " (" + c.recipes.size() + ")").toList());
        }
    }

    /** The recipes added for a category as wrappers (a recipe object of the mod goes through the factory it registered with handleRecipes). */
    private List<Recipe> wrappers(Category c) {
        List<Recipe> out = new ArrayList<>();
        for (Object o : registry.recipes.getOrDefault(c.uid, List.of())) {
            IRecipeWrapper w = null;
            try {
                if (o instanceof IRecipeWrapper rw) {
                    w = rw;
                } else if (o != null) {
                    for (var h : registry.handlers) {
                        if (h.uid.equals(c.uid) && h.recipeClass.isInstance(o)) {
                            @SuppressWarnings("unchecked")
                            var factory = (IRecipeWrapperFactory<Object>) h.factory;
                            w = factory.getRecipeWrapper(o);
                            break;
                        }
                    }
                }
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.add(o.getClass())) LOG.warn("1.12.2 JEI recipe {} of {} has no wrapper: {}", o.getClass().getName(), c.uid, e.toString());
            }
            if (w != null) out.add(new Recipe(w, c));
            else if (o != null && FAILED.add(o.getClass())) LOG.warn("1.12.2 JEI recipe {} of {} is no recipe wrapper and no handler takes it; dropped", o.getClass().getName(), c.uid);
        }
        return out;
    }

    private mezz.jei.api.gui.drawable.IDrawable icon(Category c, mezz.jei.api.helpers.IGuiHelper gui) {
        try {
            IDrawable own = c.legacy.getIcon();
            if (own != null) return modern(own);
        } catch (RuntimeException | LinkageError e) {
            // the catalyst below
        }
        for (var cat : registry.catalysts) {
            if (cat.uids.contains(c.uid) && cat.ingredient instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack s && !s.isEmpty()) {
                return gui.createDrawableItemStack(Stacks1122.toModern(s));
            }
        }
        return gui.createDrawableItemStack(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CRAFTING_TABLE));
    }

    private static String sanitize(String s) {
        String out = s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_./-]", "_");
        return out.isEmpty() ? "category" : out;
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (var cat : registry.catalysts) {
            List<RecipeType<?>> types = new ArrayList<>();
            for (String uid : cat.uids) {
                RecipeType<?> t = typeOf(uid);
                if (t != null) types.add(t);
            }
            if (types.isEmpty()) continue;
            try {
                if (cat.ingredient instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack s && !s.isEmpty()) {
                    registration.addRecipeCatalyst(Stacks1122.toModern(s), types.toArray(new RecipeType[0]));
                }
            } catch (RuntimeException e) {
                LOG.debug("JEI refused a 1.12.2 catalyst for {}: {}", cat.uids, e.toString());
            }
        }
    }

    /** The modern type of a legacy category uid: a bridged category, or one of the vanilla ones. */
    private RecipeType<?> typeOf(String uid) {
        for (Category c : categories) if (c.uid.equals(uid)) return c.type;
        return switch (uid) {
            case legacyconnector.v1_12_2.mezz.jei.api.recipe.VanillaRecipeCategoryUid.CRAFTING -> RecipeTypes.CRAFTING;
            case legacyconnector.v1_12_2.mezz.jei.api.recipe.VanillaRecipeCategoryUid.SMELTING -> RecipeTypes.SMELTING;
            case legacyconnector.v1_12_2.mezz.jei.api.recipe.VanillaRecipeCategoryUid.FUEL -> RecipeTypes.FUELING;
            case legacyconnector.v1_12_2.mezz.jei.api.recipe.VanillaRecipeCategoryUid.BREWING -> RecipeTypes.BREWING;
            case legacyconnector.v1_12_2.mezz.jei.api.recipe.VanillaRecipeCategoryUid.ANVIL -> RecipeTypes.ANVIL;
            default -> null;
        };
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (Category c : categories) if (!c.recipes.isEmpty()) registration.addRecipes(c.type, c.recipes);
        registerVanillaRecipes(registration);
        for (var info : registry.info) {
            Component[] lines = new Component[info.keys.length];
            for (int i = 0; i < lines.length; i++) lines[i] = Component.translatable(info.keys[i]);
            List<net.minecraft.world.item.ItemStack> items = new ArrayList<>();
            List<net.neoforged.neoforge.fluids.FluidStack> fluids = new ArrayList<>();
            for (Object o : info.ingredients) {
                if (o instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack s && !s.isEmpty()) items.add(Stacks1122.toModern(s));
                else if (o instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack f) fluids.add(FluidBridge1122.toModern(f));
            }
            try {
                if (!items.isEmpty()) registration.addItemStackInfo(items, lines);
                if (!fluids.isEmpty()) registration.addIngredientInfo(fluids, NeoForgeTypes.FLUID_STACK, lines);
            } catch (RuntimeException e) {
                LOG.debug("JEI refused 1.12.2 ingredient info: {}", e.toString());
            }
        }
    }

    /** The legacy form of what the modern JEI holds (items and fluids are the shim's, a mod's own types are the same objects). */
    private static Object legacyIngredient(Object modern) {
        if (modern instanceof net.minecraft.world.item.ItemStack s) return Stacks1122.fromModern(s);
        if (modern instanceof net.neoforged.neoforge.fluids.FluidStack f) return FluidBridge1122.fromModern(f);
        return modern;
    }

    /** Ghost ingredient handlers (dragging an ingredient from the list into a slot of the GUI): the modern JEI has the same hook. */
    private void registerGhosts(IGuiHandlerRegistration registration) {
        if (registry.ghosts.isEmpty()) return;
        registration.addGhostIngredientHandler(org.kylepitcock.legacyconnector.v1_12_2.client.LegacyContainerScreen1122.class,
                new mezz.jei.api.gui.handlers.IGhostIngredientHandler<org.kylepitcock.legacyconnector.v1_12_2.client.LegacyContainerScreen1122>() {
                    @SuppressWarnings({"unchecked", "rawtypes"})
                    @Override
                    public <I> List<Target<I>> getTargetsTyped(org.kylepitcock.legacyconnector.v1_12_2.client.LegacyContainerScreen1122 screen,
                            mezz.jei.api.ingredients.ITypedIngredient<I> ingredient, boolean doStart) {
                        var gui = screen.legacy();
                        List<Target<I>> out = new ArrayList<>();
                        if (gui == null) return out;
                        Object legacy = legacyIngredient(ingredient.getIngredient());
                        for (Ghost g : registry.ghosts) {
                            if (!g.guiClass().isInstance(gui)) continue;
                            try {
                                var targets = ((legacyconnector.v1_12_2.mezz.jei.api.gui.IGhostIngredientHandler) g.handler()).getTargets(gui, legacy, doStart);
                                if (targets == null) continue;
                                for (Object o : targets) {
                                    var t = (legacyconnector.v1_12_2.mezz.jei.api.gui.IGhostIngredientHandler.Target) o;
                                    java.awt.Rectangle r = t.getArea();
                                    var area = new net.minecraft.client.renderer.Rect2i(r.x, r.y, r.width, r.height);
                                    out.add(new Target<I>() {
                                        @Override
                                        public net.minecraft.client.renderer.Rect2i getArea() {
                                            return area;
                                        }

                                        @Override
                                        public void accept(I value) {
                                            t.accept(legacyIngredient(value));
                                        }
                                    });
                                }
                            } catch (RuntimeException | LinkageError e) {
                                if (FAILED.add(g.handler().getClass())) LOG.warn("1.12.2 JEI ghost handler {} failed: {}", g.handler().getClass().getName(), e.toString());
                            }
                        }
                        return out;
                    }

                    @Override
                    public void onComplete() {
                        for (Ghost g : registry.ghosts) {
                            try {
                                g.handler().onComplete();
                            } catch (RuntimeException | LinkageError e) {
                                LOG.debug("1.12.2 JEI ghost handler {} onComplete failed: {}", g.handler().getClass().getName(), e.toString());
                            }
                        }
                    }
                });
    }

    private static legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<Object> legacyFocus(mezz.jei.api.recipe.IFocus<?> focus) {
        var mode = focus.getRole() == RecipeIngredientRole.OUTPUT ? legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus.Mode.OUTPUT : legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus.Mode.INPUT;
        return new Helpers.Focus<>(legacyIngredient(focus.getTypedValue().getIngredient()), mode);
    }

    /** Recipe registry plugins (a plugin answering lookups itself) are the modern recipe manager plugins, for the bridged categories. */
    @Override
    public void registerAdvanced(mezz.jei.api.registration.IAdvancedRegistration registration) {
        if (registry.registryPlugins.isEmpty()) return;
        registration.addRecipeManagerPlugin(new mezz.jei.api.recipe.advanced.IRecipeManagerPlugin() {
            @Override
            public <V> List<RecipeType<?>> getRecipeTypes(mezz.jei.api.recipe.IFocus<V> focus) {
                List<RecipeType<?>> out = new ArrayList<>();
                var legacy = legacyFocus(focus);
                for (var p : registry.registryPlugins) {
                    try {
                        var uids = p.getRecipeCategoryUids(legacy);
                        if (uids != null) for (String uid : uids) {
                            RecipeType<?> t = typeOf(uid);
                            if (t != null && !out.contains(t)) out.add(t);
                        }
                    } catch (RuntimeException | LinkageError e) {
                        if (FAILED.add(p.getClass())) LOG.warn("1.12.2 JEI registry plugin {} failed: {}", p.getClass().getName(), e.toString());
                    }
                }
                return out;
            }

            @SuppressWarnings({"unchecked", "rawtypes"})
            @Override
            public <T, V> List<T> getRecipes(mezz.jei.api.recipe.category.IRecipeCategory<T> category, mezz.jei.api.recipe.IFocus<V> focus) {
                List<T> out = new ArrayList<>();
                if (!(category instanceof Category c)) return out;
                var legacy = legacyFocus(focus);
                for (var p : registry.registryPlugins) {
                    try {
                        var wrappers = p.getRecipeWrappers(c.legacy, legacy);
                        if (wrappers != null) for (Object w : wrappers) out.add((T) new Recipe((IRecipeWrapper) w, c));
                    } catch (RuntimeException | LinkageError e) {
                        if (FAILED.add(p.getClass())) LOG.warn("1.12.2 JEI registry plugin {} failed: {}", p.getClass().getName(), e.toString());
                    }
                }
                return out;
            }

            @SuppressWarnings({"unchecked", "rawtypes"})
            @Override
            public <T> List<T> getRecipes(mezz.jei.api.recipe.category.IRecipeCategory<T> category) {
                List<T> out = new ArrayList<>();
                if (!(category instanceof Category c)) return out;
                for (var p : registry.registryPlugins) {
                    try {
                        var wrappers = p.getRecipeWrappers(c.legacy);
                        if (wrappers != null) for (Object w : wrappers) out.add((T) new Recipe((IRecipeWrapper) w, c));
                    } catch (RuntimeException | LinkageError e) {
                        if (FAILED.add(p.getClass())) LOG.warn("1.12.2 JEI registry plugin {} failed: {}", p.getClass().getName(), e.toString());
                    }
                }
                return out;
            }
        });
    }

    /** Recipes a plugin added to the vanilla anvil, brewing, crafting or smelting category become the modern ones. */
    private void registerVanillaRecipes(IRecipeRegistration registration) {
        var factory = registration.getVanillaRecipeFactory();
        List<mezz.jei.api.recipe.vanilla.IJeiAnvilRecipe> anvil = new ArrayList<>();
        List<mezz.jei.api.recipe.vanilla.IJeiBrewingRecipe> brewing = new ArrayList<>();
        for (Object o : registry.recipes.getOrDefault(legacyconnector.v1_12_2.mezz.jei.api.recipe.VanillaRecipeCategoryUid.ANVIL, List.of())) {
            try {
                if (o instanceof VanillaRecipes.Anvil a) anvil.add(factory.createAnvilRecipe(Stacks1122.toModern(a.left()), modernStacks(a.rights()), modernStacks(a.outputs())));
            } catch (RuntimeException e) {
                LOG.debug("JEI refused a 1.12.2 anvil recipe: {}", e.toString());
            }
        }
        for (Object o : registry.recipes.getOrDefault(legacyconnector.v1_12_2.mezz.jei.api.recipe.VanillaRecipeCategoryUid.BREWING, List.of())) {
            try {
                if (o instanceof VanillaRecipes.Brewing b) brewing.add(factory.createBrewingRecipe(modernStacks(b.ingredients()), Stacks1122.toModern(b.input()), Stacks1122.toModern(b.output())));
            } catch (RuntimeException e) {
                LOG.debug("JEI refused a 1.12.2 brewing recipe: {}", e.toString());
            }
        }
        List<net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>> crafting = new ArrayList<>();
        List<net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.SmeltingRecipe>> smelting = new ArrayList<>();
        int n = 0;
        for (Object o : registry.recipes.getOrDefault(legacyconnector.v1_12_2.mezz.jei.api.recipe.VanillaRecipeCategoryUid.CRAFTING, List.of())) {
            try {
                if (o instanceof IRecipeWrapper w) {
                    var r = VanillaRecipes.crafting(w, n++);
                    if (r != null) crafting.add(r);
                }
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.add(o.getClass())) LOG.debug("JEI refused a 1.12.2 crafting recipe {}: {}", o.getClass().getName(), e.toString());
            }
        }
        for (Object o : registry.recipes.getOrDefault(legacyconnector.v1_12_2.mezz.jei.api.recipe.VanillaRecipeCategoryUid.SMELTING, List.of())) {
            try {
                if (o instanceof IRecipeWrapper w) {
                    var r = VanillaRecipes.smelting(w, n++);
                    if (r != null) smelting.add(r);
                }
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.add(o.getClass())) LOG.debug("JEI refused a 1.12.2 smelting recipe {}: {}", o.getClass().getName(), e.toString());
            }
        }
        if (!crafting.isEmpty()) registration.addRecipes(RecipeTypes.CRAFTING, crafting);
        if (!smelting.isEmpty()) registration.addRecipes(RecipeTypes.SMELTING, smelting);
        if (!anvil.isEmpty()) registration.addRecipes(RecipeTypes.ANVIL, anvil);
        if (!brewing.isEmpty()) registration.addRecipes(RecipeTypes.BREWING, brewing);
    }

    private static List<net.minecraft.world.item.ItemStack> modernStacks(List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> in) {
        List<net.minecraft.world.item.ItemStack> out = new ArrayList<>();
        if (in != null) for (var s : in) if (s != null && !s.isEmpty()) out.add(Stacks1122.toModern(s));
        return out;
    }

    @Override
    public void registerRecipeTransferHandlers(mezz.jei.api.registration.IRecipeTransferRegistration registration) {
        Jei1122Transfer.register(registration, registry.transfers, uid -> {
            for (Category c : categories) if (c.uid.equals(uid)) return c;
            return null;
        });
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registerGhosts(registration);
        if (registry.clickAreas.isEmpty() && registry.guiHandlers.isEmpty()) return;
        registration.addGuiContainerHandler(org.kylepitcock.legacyconnector.v1_12_2.client.LegacyContainerScreen1122.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<org.kylepitcock.legacyconnector.v1_12_2.client.LegacyContainerScreen1122>() {
                    @Override
                    public java.util.Collection<mezz.jei.api.gui.handlers.IGuiClickableArea> getGuiClickableAreas(
                            org.kylepitcock.legacyconnector.v1_12_2.client.LegacyContainerScreen1122 screen, double mouseX, double mouseY) {
                        var gui = screen.legacy();
                        if (gui == null) return List.of();
                        List<mezz.jei.api.gui.handlers.IGuiClickableArea> out = new ArrayList<>();
                        for (var a : registry.clickAreas) {
                            if (!a.guiClass.isInstance(gui)) continue;
                            List<RecipeType<?>> types = new ArrayList<>();
                            for (String uid : a.uids) {
                                RecipeType<?> t = typeOf(uid);
                                if (t != null) types.add(t);
                            }
                            if (!types.isEmpty()) out.add(mezz.jei.api.gui.handlers.IGuiClickableArea.createBasic(a.x, a.y, a.w, a.h, types.toArray(new RecipeType[0])));
                        }
                        return out;
                    }

                    @Override
                    public List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(org.kylepitcock.legacyconnector.v1_12_2.client.LegacyContainerScreen1122 screen) {
                        var gui = screen.legacy();
                        if (gui == null) return List.of();
                        List<net.minecraft.client.renderer.Rect2i> out = new ArrayList<>();
                        for (var h : registry.guiHandlers) {
                            try {
                                if (!h.getGuiContainerClass().isInstance(gui)) continue;
                                @SuppressWarnings("unchecked")
                                var handler = (legacyconnector.v1_12_2.mezz.jei.api.gui.IAdvancedGuiHandler<legacyconnector.v1_12_2.net.minecraft.client.gui.inventory.GuiContainer>) h;
                                var areas = handler.getGuiExtraAreas(gui);
                                if (areas != null) for (var r : areas) out.add(new net.minecraft.client.renderer.Rect2i(r.x, r.y, r.width, r.height));
                            } catch (RuntimeException | LinkageError e) {
                                if (FAILED.add(h.getClass())) LOG.warn("1.12.2 JEI GUI handler {} failed: {}", h.getClass().getName(), e.toString());
                            }
                        }
                        return out;
                    }
                });
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        Helpers.runtime = runtime;
        List<net.minecraft.world.item.ItemStack> items = new ArrayList<>();
        List<net.neoforged.neoforge.fluids.FluidStack> fluids = new ArrayList<>();
        for (Object o : Helpers.BLACKLIST) {
            if (o instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack s && !s.isEmpty()) items.add(Stacks1122.toModern(s));
            else if (o instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack f) fluids.add(FluidBridge1122.toModern(f));
        }
        try {
            if (!items.isEmpty()) runtime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK, items);
            if (!fluids.isEmpty()) runtime.getIngredientManager().removeIngredientsAtRuntime(NeoForgeTypes.FLUID_STACK, fluids);
        } catch (RuntimeException e) {
            LOG.debug("JEI refused to hide 1.12.2 ingredients: {}", e.toString());
        }
        for (IModPlugin p : plugins) guard(p, "onRuntimeAvailable", () -> p.onRuntimeAvailable(Helpers.RUNTIME));
    }

    // ------------------------------------------------------------------ what the legacy plugins register

    record Handler(Class<?> recipeClass, IRecipeWrapperFactory<?> factory, String uid) {}

    record Catalyst(Object ingredient, List<String> uids) {}

    record ClickArea(Class<?> guiClass, int x, int y, int w, int h, String[] uids) {}

    record Info(List<?> ingredients, String[] keys) {}

    record Ghost(Class<?> guiClass, legacyconnector.v1_12_2.mezz.jei.api.gui.IGhostIngredientHandler<?> handler) {}

    static final class Registry implements legacyconnector.v1_12_2.mezz.jei.api.IModRegistry {
        final Map<String, List<Object>> recipes = new LinkedHashMap<>();
        final List<Handler> handlers = new ArrayList<>();
        final List<Catalyst> catalysts = new ArrayList<>();
        final List<ClickArea> clickAreas = new ArrayList<>();
        final List<Info> info = new ArrayList<>();
        final List<legacyconnector.v1_12_2.mezz.jei.api.gui.IAdvancedGuiHandler<?>> guiHandlers = new ArrayList<>();
        /** Categories registered from register() (JEI 3 style) instead of registerCategories. */
        final List<IRecipeCategory<?>> extraCategories = new ArrayList<>();
        /** JEI 3 recipe handlers and the recipe objects waiting for them. */
        final List<legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeHandler<?>> jei3Handlers = new ArrayList<>();
        final List<Object> pendingRecipes = new ArrayList<>();
        final List<Jei1122Transfer.Entry> transfers = new ArrayList<>();
        final List<Ghost> ghosts = new ArrayList<>();
        final List<legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeRegistryPlugin> registryPlugins = new ArrayList<>();
        /** The wrapper made for a recipe object of a JEI 3 plugin, to take it away again. */
        final Map<Object, IRecipeWrapper> wrapperOf = new java.util.IdentityHashMap<>();

        void clear() {
            wrapperOf.clear();
            extraCategories.clear();
            jei3Handlers.clear();
            pendingRecipes.clear();
            transfers.clear();
            ghosts.clear();
            registryPlugins.clear();
            recipes.clear();
            handlers.clear();
            catalysts.clear();
            clickAreas.clear();
            info.clear();
            guiHandlers.clear();
        }

        @Override
        public legacyconnector.v1_12_2.mezz.jei.api.IJeiHelpers getJeiHelpers() {
            return Helpers.INSTANCE;
        }

        @Override
        public legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRegistry getIngredientRegistry() {
            return Helpers.INGREDIENTS;
        }

        @Override
        public void addRecipes(java.util.Collection<?> list, String uid) {
            if (list != null && uid != null) recipes.computeIfAbsent(uid, k -> new ArrayList<>()).addAll(list);
        }

        @Override
        public <T> void handleRecipes(Class<T> recipeClass, IRecipeWrapperFactory<T> factory, String uid) {
            if (recipeClass != null && factory != null && uid != null) handlers.add(new Handler(recipeClass, factory, uid));
        }

        @Override
        public void addRecipeClickArea(Class<? extends legacyconnector.v1_12_2.net.minecraft.client.gui.inventory.GuiContainer> guiClass, int x, int y, int w, int h, String... uids) {
            if (guiClass != null && uids != null) clickAreas.add(new ClickArea(guiClass, x, y, w, h, uids));
        }

        @Override
        public void addRecipeCatalyst(Object ingredient, String... uids) {
            if (ingredient != null && uids != null) catalysts.add(new Catalyst(ingredient, List.of(uids)));
        }

        @Override
        public <T> void addIngredientInfo(T ingredient, IIngredientType<T> type, String... keys) {
            info.add(new Info(List.of(ingredient), keys));
        }

        @Override
        public <T> void addIngredientInfo(List<T> ingredients, IIngredientType<T> type, String... keys) {
            info.add(new Info(List.copyOf(ingredients), keys));
        }

        @Override
        public <T> void addIngredientInfo(T ingredient, Class<? extends T> cls, String... keys) {
            info.add(new Info(List.of(ingredient), keys));
        }

        @Override
        public <T> void addIngredientInfo(List<T> ingredients, Class<? extends T> cls, String... keys) {
            info.add(new Info(List.copyOf(ingredients), keys));
        }

        @Override
        public void addAdvancedGuiHandlers(legacyconnector.v1_12_2.mezz.jei.api.gui.IAdvancedGuiHandler<?>... list) {
            if (list != null) for (var h : list) if (h != null) guiHandlers.add(h);
        }

        @Override
        public legacyconnector.v1_12_2.mezz.jei.api.recipe.transfer.IRecipeTransferRegistry getRecipeTransferRegistry() {
            return Jei1122Transfer.registry(transfers);
        }

        @Override
        public void addRecipeCategories(IRecipeCategory<?>... categories) {
            if (categories != null) for (var c : categories) if (c != null) extraCategories.add(c);
        }

        @Override
        public void addRecipeHandlers(legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeHandler<?>... handlers) {
            if (handlers != null) for (var h : handlers) if (h != null) jei3Handlers.add(h);
        }

        @Override
        public void addRecipes(java.util.Collection<?> list) {
            if (list != null) pendingRecipes.addAll(list);
        }

        @Override
        public void addRecipeRegistryPlugin(legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeRegistryPlugin plugin) {
            if (plugin != null) registryPlugins.add(plugin);
        }

        @Override
        public void addGhostIngredientHandler(Class<? extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiScreen> guiClass, legacyconnector.v1_12_2.mezz.jei.api.gui.IGhostIngredientHandler<?> handler) {
            if (handler != null && guiClass != null) ghosts.add(new Ghost(guiClass, handler));
        }

        /** The JEI 3 handler of a recipe object: the category and the wrapper, or null when no handler takes it. */
        @SuppressWarnings({"unchecked", "rawtypes"})
        Map.Entry<String, IRecipeWrapper> handle(Object recipe) {
            for (var h : jei3Handlers) {
                if (!h.getRecipeClass().isInstance(recipe)) continue;
                var handler = (legacyconnector.v1_12_2.mezz.jei.api.recipe.IRecipeHandler) h;
                if (!handler.isRecipeValid(recipe)) return null;
                String uid = handler.getRecipeCategoryUid(recipe);
                IRecipeWrapper w = handler.getRecipeWrapper(recipe);
                return uid == null || w == null ? null : Map.entry(uid, w);
            }
            return null;
        }

        /** Runs once the plugins have registered: recipe objects added without a category go through the handlers. */
        void resolvePending() {
            for (Object o : pendingRecipes) {
                try {
                    var e = handle(o);
                    if (e != null) {
                        recipes.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue());
                        wrapperOf.put(o, e.getValue());
                    }
                    else if (o != null && FAILED.add(o.getClass())) LOG.warn("1.12.2 JEI recipe {} has no handler; dropped", o.getClass().getName());
                } catch (RuntimeException | LinkageError ex) {
                    if (o != null && FAILED.add(o.getClass())) LOG.warn("1.12.2 JEI recipe {} failed in its handler: {}", o.getClass().getName(), ex.toString());
                }
            }
            pendingRecipes.clear();
        }
    }

    // ------------------------------------------------------------------ categories

    /** One shown legacy recipe: its wrapper and its category. */
    record Recipe(IRecipeWrapper wrapper, Category category) {}

    static final class Category implements mezz.jei.api.recipe.category.IRecipeCategory<Recipe> {
        final IRecipeCategory<IRecipeWrapper> legacy;
        final RecipeType<Recipe> type;
        final String uid;
        final List<Recipe> recipes = new ArrayList<>();
        final IDrawable background;
        final Component title;
        mezz.jei.api.gui.drawable.IDrawable icon;

        Category(IRecipeCategory<IRecipeWrapper> legacy, RecipeType<Recipe> type, String uid) {
            this.legacy = legacy;
            this.type = type;
            this.uid = uid;
            this.background = legacy.getBackground();
            String t = legacy.getTitle();
            this.title = Component.literal(t == null ? uid : t);
        }

        @Override
        public RecipeType<Recipe> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return title;
        }

        @Override
        public int getWidth() {
            return background == null ? 160 : Math.max(1, background.getWidth());
        }

        @Override
        public int getHeight() {
            return background == null ? 60 : Math.max(1, background.getHeight());
        }

        @Override
        public mezz.jei.api.gui.drawable.IDrawable getIcon() {
            return icon;
        }

        /** The legacy layout of a recipe: the category's own code run on its wrapper. */
        Layout layoutOf(Recipe recipe) {
            return layoutOf(recipe, null);
        }

        Layout layoutOf(Recipe recipe, legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<?> focus) {
            Ingredients ingredients = new Ingredients();
            Layout layout = new Layout(legacy);
            layout.focus = focus;
            layout.ingredients = ingredients;
            try {
                recipe.wrapper().getIngredients(ingredients);
                if (recipe.wrapper() instanceof legacyconnector.v1_12_2.mezz.jei.api.recipe.wrapper.ICustomCraftingRecipeWrapper custom) {
                    custom.setRecipe(layout, ingredients);
                } else {
                    legacy.setRecipe(layout, recipe.wrapper(), ingredients);
                }
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.add(legacy.getClass())) LOG.warn("1.12.2 JEI category {} failed to lay out a recipe", uid, e);
            }
            return layout;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
            // categories whose slots cycle through several recipes narrow them to what was looked up (Thermal's Fluid Transposer)
            legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<?> focus = null;
            try {
                var first = focuses == null ? null : focuses.getAllFocuses().stream().findFirst().orElse(null);
                if (first != null) focus = legacyFocus(first);
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.add(legacy.getClass())) LOG.debug("1.12.2 JEI focus of {} not passed on: {}", uid, e.toString());
            }
            layoutOf(recipe, focus).emit(builder);
        }

        /** JEI 4 drew the background at the recipe's origin, then the category's extras and the wrapper's info, as legacy GUI drawing. */
        @Override
        public void draw(Recipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            var mc = legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft();
            RenderContext.beginGui(graphics);
            try {
                legacyconnector.v1_12_2.net.minecraft.client.renderer.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                if (background != null) background.draw(mc, 0, 0);
                legacy.drawExtras(mc);
                recipe.wrapper().drawInfo(mc, getWidth(), getHeight(), (int) mouseX, (int) mouseY);
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.add(recipe.wrapper().getClass())) LOG.warn("1.12.2 JEI category {} failed to draw a recipe", uid, e);
            } finally {
                RenderContext.end();
            }
        }

        @Override
        public List<Component> getTooltipStrings(Recipe recipe, IRecipeSlotsView slots, double mouseX, double mouseY) {
            List<Component> out = new ArrayList<>();
            try {
                var own = legacy.getTooltipStrings((int) mouseX, (int) mouseY);
                if (own != null) for (String s : own) out.add(Component.literal(s));
                var wrapper = recipe.wrapper().getTooltipStrings((int) mouseX, (int) mouseY);
                if (wrapper != null) for (String s : wrapper) out.add(Component.literal(s));
            } catch (RuntimeException | LinkageError e) {
                if (FAILED.add(recipe.wrapper().getClass())) LOG.debug("1.12.2 JEI tooltip of {} failed: {}", uid, e.toString());
            }
            return out;
        }
    }

    // ------------------------------------------------------------------ ingredients and slots

    static final class Ingredients implements legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredients {
        final Map<Class<?>, List<List<?>>> inputs = new LinkedHashMap<>();
        final Map<Class<?>, List<List<?>>> outputs = new LinkedHashMap<>();

        private static Class<?> key(Class<?> c) {
            if (c != null && legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class.isAssignableFrom(c)) return legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class;
            if (c != null && legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack.class.isAssignableFrom(c)) return legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack.class;
            return c;
        }

        private static List<List<?>> lists(List<? extends List<?>> in) {
            List<List<?>> out = new ArrayList<>();
            if (in != null) for (List<?> l : in) out.add(l == null ? new ArrayList<>() : new ArrayList<>(l));
            return out;
        }

        private static List<List<?>> singles(List<?> in) {
            List<List<?>> out = new ArrayList<>();
            if (in != null) for (Object o : in) out.add(o == null ? new ArrayList<>() : new ArrayList<>(List.of(o)));
            return out;
        }

        @Override public <T> void setInput(IIngredientType<T> t, T v) { setInput(t.getIngredientClass(), v); }
        @Override public <T> void setInputs(IIngredientType<T> t, List<T> v) { setInputs(t.getIngredientClass(), v); }
        @Override public <T> void setInputLists(IIngredientType<T> t, List<List<T>> v) { setInputLists(t.getIngredientClass(), v); }
        @Override public <T> void setOutput(IIngredientType<T> t, T v) { setOutput(t.getIngredientClass(), v); }
        @Override public <T> void setOutputs(IIngredientType<T> t, List<T> v) { setOutputs(t.getIngredientClass(), v); }
        @Override public <T> void setOutputLists(IIngredientType<T> t, List<List<T>> v) { setOutputLists(t.getIngredientClass(), v); }
        @Override public <T> List<List<T>> getInputs(IIngredientType<T> t) { return getInputs(t.getIngredientClass()); }
        @Override public <T> List<List<T>> getOutputs(IIngredientType<T> t) { return getOutputs(t.getIngredientClass()); }

        @Override
        public void setInputIngredients(List<legacyconnector.v1_12_2.net.minecraft.item.crafting.Ingredient> list) {
            List<List<?>> out = new ArrayList<>();
            if (list != null) for (var i : list) out.add(i == null ? new ArrayList<>() : new ArrayList<>(List.of(i.getMatchingStacks())));
            inputs.put(legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class, out);
        }

        @Override public <T> void setInput(Class<? extends T> c, T v) { inputs.put(key(c), singles(java.util.Collections.singletonList(v))); }
        @Override public <T> void setInputs(Class<? extends T> c, List<T> v) { inputs.put(key(c), singles(v)); }
        @Override public <T> void setInputLists(Class<? extends T> c, List<List<T>> v) { inputs.put(key(c), lists(v)); }
        @Override public <T> void setOutput(Class<? extends T> c, T v) { outputs.put(key(c), singles(java.util.Collections.singletonList(v))); }
        @Override public <T> void setOutputs(Class<? extends T> c, List<T> v) { outputs.put(key(c), singles(v)); }
        @Override public <T> void setOutputLists(Class<? extends T> c, List<List<T>> v) { outputs.put(key(c), lists(v)); }

        @SuppressWarnings("unchecked")
        @Override
        public <T> List<List<T>> getInputs(Class<? extends T> c) {
            return (List<List<T>>) (List<?>) inputs.getOrDefault(key(c), new ArrayList<>());
        }

        @SuppressWarnings("unchecked")
        @Override
        public <T> List<List<T>> getOutputs(Class<? extends T> c) {
            return (List<List<T>>) (List<?>) outputs.getOrDefault(key(c), new ArrayList<>());
        }
    }

    /** One slot of a legacy layout. */
    static final class Slot<T> implements legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiIngredient<T> {
        final boolean input;
        final int x, y, w, h;
        /** Where the ingredient sits inside the frame (an item one pixel in). */
        int insetX, insetY;
        int capacity;
        boolean showCapacity;
        IDrawable overlay;
        IDrawable background;
        final List<T> stacks = new ArrayList<>();

        Slot(boolean input, int x, int y, int w, int h) {
            this.input = input;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        @Override public List<T> getAllIngredients() { return stacks; }
        @Override public T getDisplayedIngredient() { return stacks.isEmpty() ? null : stacks.get(0); }
        @Override public boolean isInput() { return input; }
    }

    /** The slots of one ingredient type, as JEI 4's GuiIngredientGroup kept them. */
    static class Group<T> implements legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiIngredientGroup<T> {
        final Class<?> kind;
        final java.util.TreeMap<Integer, Slot<T>> slots = new java.util.TreeMap<>();
        final List<legacyconnector.v1_12_2.mezz.jei.api.gui.ITooltipCallback<T>> tooltips = new ArrayList<>();

        Group(Class<?> kind) {
            this.kind = kind;
        }

        /** JEI 4 set the recipe's inputs into the input slots and its outputs into the output slots, both in slot order. */
        @SuppressWarnings("unchecked")
        @Override
        public void set(legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredients ingredients) {
            if (!(ingredients instanceof Ingredients ing)) return;
            List<List<?>> in = ing.inputs.getOrDefault(kind, List.of());
            List<List<?>> out = ing.outputs.getOrDefault(kind, List.of());
            int i = 0, o = 0;
            for (var e : slots.entrySet()) {
                if (e.getValue().input) {
                    if (i < in.size()) set(e.getKey(), (List<T>) in.get(i));
                    i++;
                } else {
                    if (o < out.size()) set(e.getKey(), (List<T>) out.get(o));
                    o++;
                }
            }
        }

        @Override
        public void set(int slot, List<T> list) {
            Slot<T> s = slots.get(slot);
            if (s == null) return;
            s.stacks.clear();
            if (list != null) for (T t : list) if (t != null) s.stacks.add(t);
        }

        @Override
        public void set(int slot, T one) {
            set(slot, one == null ? List.of() : java.util.Collections.singletonList(one));
        }

        @Override
        public void setBackground(int slot, IDrawable background) {
            Slot<T> s = slots.get(slot);
            if (s != null) s.background = background;
        }

        @Override
        public void addTooltipCallback(legacyconnector.v1_12_2.mezz.jei.api.gui.ITooltipCallback<T> callback) {
            if (callback != null) tooltips.add(callback);
        }

        @Override
        public Map<Integer, ? extends legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiIngredient<T>> getGuiIngredients() {
            return slots;
        }

        /** Item slots: an 18-pixel frame at (x, y), the item one pixel in. */
        @Override
        public void init(int slot, boolean input, int x, int y) {
            var s = new Slot<T>(input, x, y, 18, 18);
            s.insetX = 1;
            s.insetY = 1;
            slots.put(slot, s);
        }

        @Override
        public void init(int slot, boolean input, legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRenderer<T> renderer, int x, int y, int width, int height, int insetX, int insetY) {
            var s = new Slot<T>(input, x, y, width, height);
            s.insetX = insetX;
            s.insetY = insetY;
            slots.put(slot, s);
        }

        @Override
        public void setOverrideDisplayFocus(legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<T> focus) {
        }
    }

    static final class ItemGroup extends Group<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> implements legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiItemStackGroup {
        ItemGroup() {
            super(legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class);
        }
    }

    static final class FluidGroup extends Group<legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack> implements legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiFluidStackGroup {
        FluidGroup() {
            super(legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack.class);
        }

        @Override
        public void init(int slot, boolean input, int x, int y) {
            init(slot, input, x, y, 16, 16, 1000, false, null);
        }

        @Override
        public void init(int slot, boolean input, int x, int y, int width, int height, int capacityMb, boolean showCapacity, IDrawable overlay) {
            var s = new Slot<legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack>(input, x, y, width, height);
            s.capacity = Math.max(1, capacityMb);
            s.showCapacity = showCapacity;
            s.overlay = overlay;
            slots.put(slot, s);
        }
    }

    static final class Layout implements legacyconnector.v1_12_2.mezz.jei.api.gui.IRecipeLayout {
        final ItemGroup items = new ItemGroup();
        final FluidGroup fluids = new FluidGroup();
        final IRecipeCategory<?> category;
        final Map<Class<?>, Group<?>> others = new LinkedHashMap<>();
        boolean shapeless;

        Layout(IRecipeCategory<?> category) {
            this.category = category;
        }

        @Override public IRecipeCategory<?> getRecipeCategory() { return category; }

        @Override public legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiItemStackGroup getItemStacks() { return items; }
        @Override public legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiFluidStackGroup getFluidStacks() { return fluids; }

        @SuppressWarnings("unchecked")
        @Override
        public <T> legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiIngredientGroup<T> getIngredientsGroup(IIngredientType<T> type) {
            return getIngredientsGroup((Class<T>) type.getIngredientClass());
        }

        @SuppressWarnings("unchecked")
        @Override
        public <T> legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiIngredientGroup<T> getIngredientsGroup(Class<T> cls) {
            if (cls != null && legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack.class.isAssignableFrom(cls)) return (legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiIngredientGroup<T>) fluids;
            if (cls != null && ModIngredientTypes.of(cls) != null) return (legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiIngredientGroup<T>) others.computeIfAbsent(cls, Group::new);
            return (legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiIngredientGroup<T>) items;
        }

        legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<?> focus;
        /** What the wrapper declared: JEI 4 found recipes by it, not by the slot flags a category passes to init (Thermal's pyrolysis tank says "input" for its creosote output). */
        Ingredients ingredients;

        /** The slot's role: the declared flag, unless the wrapper lists the slot's content only as an output (or only as an input). */
        RecipeIngredientRole roleOf(Slot<?> s) {
            boolean declared = s.input;
            RecipeIngredientRole fallback = declared ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT;
            if (ingredients == null) return fallback;
            Object first = null;
            for (Object o : s.stacks) if (o != null) { first = o; break; }
            if (first == null) return fallback;
            Class<?> key = Ingredients.key(first.getClass());
            boolean in = listed(ingredients.inputs.get(key), first);
            boolean out = listed(ingredients.outputs.get(key), first);
            if (in != out) return in ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT;
            return fallback;
        }

        private static boolean listed(List<List<?>> lists, Object o) {
            if (lists == null) return false;
            for (List<?> l : lists) {
                for (Object x : l) {
                    if (x == null) continue;
                    if (o instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack f && x instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack g) {
                        if (f.isFluidEqual(g)) return true;
                    } else if (o instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack a && x instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack b) {
                        if (a.isItemEqual(b)) return true;
                    }
                }
            }
            return false;
        }

        @Override public legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<?> getFocus() { return focus; }
        @Override public void setRecipeTransferButton(int posX, int posY) {}
        @Override public void setShapeless() { shapeless = true; }

        /** The slots of a mod's own ingredient type: the bridged modern type, drawn by the legacy renderer at the size the slot gave. */
        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void emitCustom(IRecipeLayoutBuilder builder, Class<?> cls, Group<?> group) {
            var bridged = (ModIngredientTypes.Bridged) ModIngredientTypes.of(cls);
            if (bridged == null) return;
            for (var e : group.slots.entrySet()) {
                var s = e.getValue();
                IRecipeSlotBuilder slot = builder.addSlot(s.input ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT, s.x + s.insetX, s.y + s.insetY);
                List<Object> stacks = new ArrayList<>();
                for (Object o : s.stacks) if (o != null) stacks.add(o);
                slot.addIngredients(bridged.type(), (List) stacks);
                slot.setCustomRenderer(bridged.type(), ((ModIngredientTypes.Renderer) bridged.renderer()).sized(s.w - 2 * s.insetX, s.h - 2 * s.insetY));
            }
        }

        /** An input that is an ore also takes its deepslate variant (legacy code sees the same item), so a lookup of that finds the recipe. */
        private static void addDeepslate(List<net.minecraft.world.item.ItemStack> stacks) {
            for (var stack : List.copyOf(stacks)) {
                var twin = org.kylepitcock.legacyconnector.v1_12_2.bridge.TwinOres1122.deepslateForm(stack.getItem());
                if (twin != null && stacks.stream().noneMatch(o -> o.is(twin))) {
                    stacks.add(new net.minecraft.world.item.ItemStack(twin.builtInRegistryHolder(), stack.getCount(), stack.getComponentsPatch()));
                }
            }
        }

        /** The legacy slots as modern ones (an item slot's item sat one pixel inside its frame). */
        void emit(IRecipeLayoutBuilder builder) {
            for (var e : items.slots.entrySet()) {
                int index = e.getKey();
                var s = e.getValue();
                IRecipeSlotBuilder slot = builder.addSlot(roleOf(s), s.x + s.insetX, s.y + s.insetY);
                List<net.minecraft.world.item.ItemStack> stacks = new ArrayList<>();
                // a slot of an ingredient type of the mod's own (Mekanism's gases) holds objects of that type: left out, not bridged
                for (Object o : s.stacks) if (o instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack st && !st.isEmpty()) stacks.add(Stacks1122.toModern(st));
                if (s.input) addDeepslate(stacks);
                slot.addItemStacks(stacks);
                if (s.background != null) slot.setBackground(modern(s.background), -1, -1);
                if (!items.tooltips.isEmpty()) {
                    slot.addRichTooltipCallback((view, tooltip) -> {
                        var shown = view.getDisplayedItemStack().map(Stacks1122::fromModern).orElse(null);
                        if (shown == null) return;
                        List<String> lines = new ArrayList<>();
                        for (var cb : items.tooltips) {
                            try {
                                cb.onTooltip(index, s.input, shown, lines);
                            } catch (RuntimeException | LinkageError ex) {
                                if (FAILED.add(cb.getClass())) LOG.debug("1.12.2 JEI tooltip callback {} failed: {}", cb.getClass().getName(), ex.toString());
                            }
                        }
                        for (String l : lines) tooltip.add(Component.literal(l));
                    });
                }
            }
            for (var e : fluids.slots.entrySet()) {
                int index = e.getKey();
                var s = e.getValue();
                IRecipeSlotBuilder slot = builder.addSlot(roleOf(s), s.x, s.y);
                List<net.neoforged.neoforge.fluids.FluidStack> stacks = new ArrayList<>();
                for (Object o : s.stacks) {
                    var m = o instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack st ? FluidBridge1122.toModern(st) : null;
                    if (m != null && !m.isEmpty()) stacks.add(m);
                }
                slot.setFluidRenderer(s.capacity, s.showCapacity, s.w, s.h);
                slot.addIngredients(NeoForgeTypes.FLUID_STACK, stacks);
                if (s.overlay != null) slot.setOverlay(modern(s.overlay), 0, 0);
                if (s.background != null) slot.setBackground(modern(s.background), 0, 0);
                if (!fluids.tooltips.isEmpty()) {
                    slot.addRichTooltipCallback((view, tooltip) -> {
                        var shown = view.getDisplayedIngredient(NeoForgeTypes.FLUID_STACK).map(FluidBridge1122::fromModern).orElse(null);
                        if (shown == null) return;
                        List<String> lines = new ArrayList<>();
                        for (var cb : fluids.tooltips) {
                            try {
                                cb.onTooltip(index, s.input, shown, lines);
                            } catch (RuntimeException | LinkageError ex) {
                                if (FAILED.add(cb.getClass())) LOG.debug("1.12.2 JEI tooltip callback {} failed: {}", cb.getClass().getName(), ex.toString());
                            }
                        }
                        for (String l : lines) tooltip.add(Component.literal(l));
                    });
                }
            }
            for (var e : others.entrySet()) emitCustom(builder, e.getKey(), e.getValue());
            if (shapeless) builder.setShapeless();
        }
    }

    /** A legacy drawable where the modern JEI draws (icons, slot backgrounds and overlays), as legacy GUI drawing. */
    static mezz.jei.api.gui.drawable.IDrawable modern(IDrawable legacy) {
        return new mezz.jei.api.gui.drawable.IDrawable() {
            @Override
            public int getWidth() {
                return legacy.getWidth();
            }

            @Override
            public int getHeight() {
                return legacy.getHeight();
            }

            @Override
            public void draw(GuiGraphics graphics, int x, int y) {
                RenderContext.beginGui(graphics);
                try {
                    legacy.draw(legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft(), x, y);
                } catch (RuntimeException | LinkageError e) {
                    if (FAILED.add(legacy.getClass())) LOG.debug("1.12.2 JEI drawable {} failed: {}", legacy.getClass().getName(), e.toString());
                } finally {
                    RenderContext.end();
                }
            }
        };
    }

    // ------------------------------------------------------------------ JEI 4's helpers

    /** A part of a texture (JEI 4's DrawableResource): padding around it, masks cutting it while it animates. */
    record TextureDrawable(legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation texture, int u, int v, int width, int height,
                           int padTop, int padBottom, int padLeft, int padRight, int texWidth, int texHeight) implements IDrawableStatic {
        @Override
        public int getWidth() {
            return width + padLeft + padRight;
        }

        @Override
        public int getHeight() {
            return height + padTop + padBottom;
        }

        @Override
        public void draw(legacyconnector.v1_12_2.net.minecraft.client.Minecraft mc, int x, int y) {
            draw(mc, x, y, 0, 0, 0, 0);
        }

        @Override
        public void draw(legacyconnector.v1_12_2.net.minecraft.client.Minecraft mc, int x, int y, int maskTop, int maskBottom, int maskLeft, int maskRight) {
            int w = width - maskLeft - maskRight;
            int h = height - maskTop - maskBottom;
            if (w <= 0 || h <= 0) return;
            legacyconnector.v1_12_2.net.minecraft.client.renderer.GlStateManager.enableBlend();
            mc.getTextureManager().bindTexture(texture);
            legacyconnector.v1_12_2.net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(x + padLeft + maskLeft, y + padTop + maskTop, u + maskLeft, v + maskTop, w, h, texWidth, texHeight);
        }
    }

    record BlankDrawable(int width, int height) implements IDrawableStatic {
        @Override public int getWidth() { return width; }
        @Override public int getHeight() { return height; }
        @Override public void draw(legacyconnector.v1_12_2.net.minecraft.client.Minecraft mc, int x, int y) {}
        @Override public void draw(legacyconnector.v1_12_2.net.minecraft.client.Minecraft mc, int x, int y, int mt, int mb, int ml, int mr) {}
    }

    /** JEI's slot frame. */
    record SlotDrawable() implements IDrawableStatic {
        @Override public int getWidth() { return 18; }
        @Override public int getHeight() { return 18; }

        @Override
        public void draw(legacyconnector.v1_12_2.net.minecraft.client.Minecraft mc, int x, int y) {
            var g = RenderContext.gui();
            if (g != null) g.blitSprite(ResourceLocation.withDefaultNamespace("container/slot"), x, y, 18, 18);
        }

        @Override
        public void draw(legacyconnector.v1_12_2.net.minecraft.client.Minecraft mc, int x, int y, int mt, int mb, int ml, int mr) {
            draw(mc, x, y);
        }
    }

    /** An item drawn as an icon. */
    record ItemDrawable(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) implements IDrawable {
        @Override public int getWidth() { return 16; }
        @Override public int getHeight() { return 16; }

        @Override
        public void draw(legacyconnector.v1_12_2.net.minecraft.client.Minecraft mc, int x, int y) {
            var g = RenderContext.gui();
            if (g != null && stack != null && !stack.isEmpty()) g.renderItem(Stacks1122.toModern(stack), x, y);
        }
    }

    /** JEI 4's TickTimer: from 0 to the maximum once per cycle (or back down), on the game's clock. */
    record TickTimer(int ticksPerCycle, int maxValue, boolean countDown) implements ITickTimer {
        @Override
        public int getValue() {
            long ticks = net.minecraft.Util.getMillis() / 50L;
            int cycle = Math.max(1, ticksPerCycle);
            int value = (int) ((ticks % cycle) * (long) (maxValue + 1) / cycle);
            value = Math.min(value, maxValue);
            return countDown ? maxValue - value : value;
        }

        @Override
        public int getMaxValue() {
            return maxValue;
        }
    }

    /** JEI 4's DrawableAnimated: the static drawable masked by the timer from the start direction. */
    record AnimatedDrawable(IDrawableStatic drawable, ITickTimer timer, IDrawableAnimated.StartDirection direction) implements IDrawableAnimated {
        @Override public int getWidth() { return drawable.getWidth(); }
        @Override public int getHeight() { return drawable.getHeight(); }

        @Override
        public void draw(legacyconnector.v1_12_2.net.minecraft.client.Minecraft mc, int x, int y) {
            int value = timer.getValue();
            int top = 0, bottom = 0, left = 0, right = 0;
            switch (direction) {
                case TOP -> bottom = value;
                case BOTTOM -> top = value;
                case LEFT -> right = value;
                case RIGHT -> left = value;
            }
            drawable.draw(mc, x, y, top, bottom, left, right);
        }
    }

    static IDrawableAnimated animated(IDrawableStatic drawable, int ticksPerCycle, IDrawableAnimated.StartDirection direction, boolean inverted) {
        if (inverted) {
            direction = switch (direction) {
                case TOP -> IDrawableAnimated.StartDirection.BOTTOM;
                case BOTTOM -> IDrawableAnimated.StartDirection.TOP;
                case LEFT -> IDrawableAnimated.StartDirection.RIGHT;
                case RIGHT -> IDrawableAnimated.StartDirection.LEFT;
            };
        }
        boolean vertical = direction == IDrawableAnimated.StartDirection.TOP || direction == IDrawableAnimated.StartDirection.BOTTOM;
        int max = vertical ? drawable.getHeight() : drawable.getWidth();
        return new AnimatedDrawable(drawable, new TickTimer(ticksPerCycle, max, !inverted), direction);
    }

    static final class Helpers implements legacyconnector.v1_12_2.mezz.jei.api.IJeiHelpers, legacyconnector.v1_12_2.mezz.jei.api.IGuiHelper,
            legacyconnector.v1_12_2.mezz.jei.api.recipe.IStackHelper, legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientBlacklist {
        static final Helpers INSTANCE = new Helpers();
        static final List<Object> BLACKLIST = new java.util.concurrent.CopyOnWriteArrayList<>();
        /** Ingredient types of a mod's own (helper, renderer, all ingredients): recorded; the modern JEI does not show them. */
        static final Map<Class<?>, Object[]> MOD_INGREDIENTS = new java.util.concurrent.ConcurrentHashMap<>();
        static volatile mezz.jei.api.helpers.IGuiHelper modernGui;
        static volatile IJeiRuntime runtime;

        static final Subtypes SUBTYPES = new Subtypes();

        static final legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRegistry INGREDIENTS = new legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRegistry() {
            @Override
            public <V> java.util.Collection<V> getAllIngredients(IIngredientType<V> type) {
                return getAllIngredients(type == null ? null : (Class<V>) type.getIngredientClass());
            }

            @SuppressWarnings("unchecked")
            @Override
            public <V> java.util.Collection<V> getAllIngredients(Class<V> cls) {
                List<Object> out = new ArrayList<>();
                if (cls == null) return (java.util.Collection<V>) out;
                if (legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class.isAssignableFrom(cls)) {
                    for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                        if (item == net.minecraft.world.item.Items.AIR) continue;
                        out.add(Stacks1122.fromModern(new net.minecraft.world.item.ItemStack(item)));
                    }
                } else if (legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack.class.isAssignableFrom(cls)) {
                    for (var fluid : net.minecraft.core.registries.BuiltInRegistries.FLUID) {
                        if (fluid == net.minecraft.world.level.material.Fluids.EMPTY || !fluid.isSource(fluid.defaultFluidState())) continue;
                        var legacy = FluidBridge1122.fromModern(new net.neoforged.neoforge.fluids.FluidStack(fluid, 1000));
                        if (legacy != null) out.add(legacy);
                    }
                }
                return (java.util.Collection<V>) out;
            }

            @Override
            public List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getFuels() {
                List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> out = new ArrayList<>();
                for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                    var stack = new net.minecraft.world.item.ItemStack(item);
                    if (!stack.isEmpty() && stack.getBurnTime(null) > 0) out.add(Stacks1122.fromModern(stack));
                }
                return out;
            }

            @Override
            public List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getPotionIngredients() {
                return new ArrayList<>();
            }

            @Override
            public <V> void addIngredientsAtRuntime(Class<V> cls, List<V> list) {
                var rt = runtime;
                if (rt == null || cls == null || list == null) return;
                try {
                    if (legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class.isAssignableFrom(cls)) {
                        List<net.minecraft.world.item.ItemStack> items = new ArrayList<>();
                        for (V v : list) if (v instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack s && !s.isEmpty()) items.add(Stacks1122.toModern(s));
                        if (!items.isEmpty()) rt.getIngredientManager().addIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK, items);
                    } else if (legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack.class.isAssignableFrom(cls)) {
                        List<net.neoforged.neoforge.fluids.FluidStack> fluids = new ArrayList<>();
                        for (V v : list) if (v instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack f) fluids.add(FluidBridge1122.toModern(f));
                        if (!fluids.isEmpty()) rt.getIngredientManager().addIngredientsAtRuntime(NeoForgeTypes.FLUID_STACK, fluids);
                    }
                } catch (RuntimeException e) {
                    LOG.debug("JEI refused 1.12.2 ingredients added at runtime: {}", e.toString());
                }
            }

            @SuppressWarnings("unchecked")
            @Override
            public <V> legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientHelper<V> getIngredientHelper(Class<V> cls) {
                Object[] o = MOD_INGREDIENTS.get(cls);
                return o == null ? null : (legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientHelper<V>) o[0];
            }

            @SuppressWarnings("unchecked")
            @Override
            public <V> legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRenderer<V> getIngredientRenderer(Class<V> cls) {
                Object[] o = MOD_INGREDIENTS.get(cls);
                return o == null ? null : (legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientRenderer<V>) o[1];
            }

            @Override
            public boolean isFuel(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
                return stack != null && !stack.isEmpty() && Stacks1122.toModern(stack).getBurnTime(null) > 0;
            }
        };

        static final legacyconnector.v1_12_2.mezz.jei.api.IJeiRuntime RUNTIME = new legacyconnector.v1_12_2.mezz.jei.api.IJeiRuntime() {
            @Override
            public legacyconnector.v1_12_2.mezz.jei.api.IRecipeRegistry getRecipeRegistry() {
                return new legacyconnector.v1_12_2.mezz.jei.api.IRecipeRegistry() {
                    @Override
                    public <V> legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<V> createFocus(legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus.Mode mode, V ingredient) {
                        return new Focus<>(ingredient, mode);
                    }

                    @SuppressWarnings("unchecked")
                    @Override
                    public <T extends IRecipeWrapper> List<T> getRecipeWrappers(IRecipeCategory<T> category) {
                        List<T> out = new ArrayList<>();
                        Category c = category == null ? null : categoryOf(category.getUid());
                        if (c != null) for (Recipe r : c.recipes) out.add((T) r.wrapper());
                        return out;
                    }

                    @Override
                    public IRecipeWrapper getRecipeWrapper(Object recipe, String uid) {
                        var bridge = current;
                        if (bridge == null || recipe == null) return null;
                        try {
                            var e = bridge.registry.handle(recipe);
                            if (e != null && (uid == null || uid.equals(e.getKey()))) return e.getValue();
                            for (var h : bridge.registry.handlers) {
                                if (h.uid.equals(uid) && h.recipeClass.isInstance(recipe)) {
                                    @SuppressWarnings("unchecked")
                                    var factory = (IRecipeWrapperFactory<Object>) h.factory;
                                    return factory.getRecipeWrapper(recipe);
                                }
                            }
                        } catch (RuntimeException | LinkageError ex) {
                            LOG.debug("1.12.2 JEI wrapper lookup failed: {}", ex.toString());
                        }
                        return null;
                    }

                    @Override
                    public void addRecipe(Object recipe) {
                        var bridge = current;
                        var e = bridge == null || recipe == null ? null : bridge.registry.handle(recipe);
                        if (e != null) {
                            bridge.registry.wrapperOf.put(recipe, e.getValue());
                            addRecipe(e.getValue(), e.getKey());
                        }
                    }

                    @Override
                    public void removeRecipe(Object recipe) {
                        var bridge = current;
                        if (bridge == null || recipe == null) return;
                        IRecipeWrapper w = bridge.registry.wrapperOf.remove(recipe);
                        if (w == null) return;
                        for (Category c : bridge.categories) removeRecipe(w, c.uid);
                    }

                    @SuppressWarnings("rawtypes")
                    @Override
                    public List<IRecipeCategory> getRecipeCategories(List<String> uids) {
                        List<IRecipeCategory> out = new ArrayList<>();
                        for (String uid : uids == null ? List.<String>of() : uids) {
                            Category c = categoryOf(uid);
                            if (c != null) out.add(c.legacy);
                        }
                        return out;
                    }

                    @SuppressWarnings("rawtypes")
                    @Override
                    public List<IRecipeCategory> getRecipeCategories() {
                        List<IRecipeCategory> out = new ArrayList<>();
                        var bridge = current;
                        if (bridge != null) for (Category c : bridge.categories) out.add(c.legacy);
                        return out;
                    }

                    @SuppressWarnings("rawtypes")
                    @Override
                    public legacyconnector.v1_12_2.mezz.jei.api.recipe.transfer.IRecipeTransferHandler getRecipeTransferHandler(legacyconnector.v1_12_2.net.minecraft.inventory.Container container, IRecipeCategory category) {
                        return Jei1122Transfer.handlerFor(container, category);
                    }

                    @Override
                    public void addRecipe(IRecipeWrapper wrapper, String uid) {
                        Category c = categoryOf(uid);
                        if (c == null || wrapper == null) return;
                        Recipe r = new Recipe(wrapper, c);
                        c.recipes.add(r);
                        try {
                            if (runtime != null) runtime.getRecipeManager().addRecipes(c.type, List.of(r));
                        } catch (RuntimeException e) {
                            LOG.debug("JEI refused a 1.12.2 recipe added at runtime to {}: {}", uid, e.toString());
                        }
                    }

                    @Override
                    public void removeRecipe(IRecipeWrapper wrapper, String uid) {
                        Category c = categoryOf(uid);
                        if (c == null || wrapper == null) return;
                        List<Recipe> gone = new ArrayList<>();
                        for (Recipe r : c.recipes) if (r.wrapper() == wrapper) gone.add(r);
                        if (gone.isEmpty()) return;
                        c.recipes.removeAll(gone);
                        try {
                            if (runtime != null) runtime.getRecipeManager().hideRecipes(c.type, gone);
                        } catch (RuntimeException e) {
                            LOG.debug("JEI refused to hide a 1.12.2 recipe of {}: {}", uid, e.toString());
                        }
                    }
                };
            }

            @Override
            public legacyconnector.v1_12_2.mezz.jei.api.IRecipesGui getRecipesGui() {
                return new legacyconnector.v1_12_2.mezz.jei.api.IRecipesGui() {
                    @Override
                    public <V> void show(legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<V> focus) {
                        var rt = runtime;
                        if (rt == null || focus == null) return;
                        var role = focus.getMode() == legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus.Mode.INPUT ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT;
                        Object v = focus.getValue();
                        var factory = rt.getJeiHelpers().getFocusFactory();
                        if (v instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack s) {
                            rt.getRecipesGui().show(factory.createFocus(role, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, Stacks1122.toModern(s)));
                        } else if (v instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack f) {
                            rt.getRecipesGui().show(factory.createFocus(role, NeoForgeTypes.FLUID_STACK, FluidBridge1122.toModern(f)));
                        }
                    }

                    @Override
                    public void showCategories(List<String> uids) {
                        var rt = runtime;
                        if (rt == null || uids == null) return;
                        List<RecipeType<?>> types = new ArrayList<>();
                        var bridge = current;
                        for (String uid : uids) {
                            RecipeType<?> t = bridge == null ? null : bridge.typeOf(uid);
                            if (t != null) types.add(t);
                        }
                        if (!types.isEmpty()) rt.getRecipesGui().showTypes(types);
                    }

                    @Override
                    public Object getIngredientUnderMouse() {
                        var rt = runtime;
                        if (rt == null) return null;
                        return rt.getRecipesGui().getIngredientUnderMouse(mezz.jei.api.constants.VanillaTypes.ITEM_STACK).map(Stacks1122::fromModern).orElse(null);
                    }
                };
            }

            @Override
            public legacyconnector.v1_12_2.mezz.jei.api.IIngredientListOverlay getIngredientListOverlay() {
                return new legacyconnector.v1_12_2.mezz.jei.api.IIngredientListOverlay() {
                    @Override
                    public Object getIngredientUnderMouse() {
                        var rt = runtime;
                        if (rt == null) return null;
                        var o = rt.getIngredientListOverlay().getIngredientUnderMouse(mezz.jei.api.constants.VanillaTypes.ITEM_STACK);
                        return o == null ? null : Stacks1122.fromModern(o);
                    }

                    @Override
                    public boolean isListDisplayed() {
                        return runtime != null && runtime.getIngredientListOverlay().isListDisplayed();
                    }
                };
            }

            @Override
            public legacyconnector.v1_12_2.mezz.jei.api.IItemListOverlay getItemListOverlay() {
                return new legacyconnector.v1_12_2.mezz.jei.api.IItemListOverlay() {
                    @Override
                    public legacyconnector.v1_12_2.net.minecraft.item.ItemStack getStackUnderMouse() {
                        var rt = runtime;
                        if (rt == null) return null;
                        var o = rt.getIngredientListOverlay().getIngredientUnderMouse(mezz.jei.api.constants.VanillaTypes.ITEM_STACK);
                        return o == null ? null : Stacks1122.fromModern(o);
                    }

                    @Override
                    public void setFilterText(String text) {
                        if (runtime != null) runtime.getIngredientFilter().setFilterText(text == null ? "" : text);
                    }

                    @Override
                    public String getFilterText() {
                        return runtime == null ? "" : runtime.getIngredientFilter().getFilterText();
                    }

                    @Override
                    public com.google.common.collect.ImmutableList<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getVisibleStacks() {
                        var rt = runtime;
                        if (rt == null) return com.google.common.collect.ImmutableList.of();
                        List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> out = new ArrayList<>();
                        for (var s : rt.getIngredientListOverlay().getVisibleIngredients(mezz.jei.api.constants.VanillaTypes.ITEM_STACK)) out.add(Stacks1122.fromModern(s));
                        return com.google.common.collect.ImmutableList.copyOf(out);
                    }
                };
            }

            @Override
            public legacyconnector.v1_12_2.mezz.jei.api.IIngredientFilter getIngredientFilter() {
                return new legacyconnector.v1_12_2.mezz.jei.api.IIngredientFilter() {
                    @Override
                    public void setFilterText(String text) {
                        if (runtime != null) runtime.getIngredientFilter().setFilterText(text == null ? "" : text);
                    }

                    @Override
                    public String getFilterText() {
                        return runtime == null ? "" : runtime.getIngredientFilter().getFilterText();
                    }
                };
            }
        };

        /** The bridged category of a legacy uid. */
        static Category categoryOf(String uid) {
            var bridge = current;
            if (bridge == null || uid == null) return null;
            for (Category c : bridge.categories) if (c.uid.equals(uid)) return c;
            return null;
        }

        record Focus<V>(V value, legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus.Mode mode) implements legacyconnector.v1_12_2.mezz.jei.api.recipe.IFocus<V> {
            @Override public V getValue() { return value; }
            @Override public Mode getMode() { return mode; }
        }

        /** Plugins cast the stack helper to JEI's StackHelper class. */
        private final legacyconnector.v1_12_2.mezz.jei.startup.StackHelper STACK_HELPER = new legacyconnector.v1_12_2.mezz.jei.startup.StackHelper() {
            @Override public List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getSubtypes(legacyconnector.v1_12_2.net.minecraft.item.ItemStack s) { return Helpers.this.getSubtypes(s); }
            @Override public List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getAllSubtypes(Iterable<?> s) { return Helpers.this.getAllSubtypes(s); }
            @Override public List<List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack>> expandRecipeItemStackInputs(List<?> in) { return Helpers.this.expandRecipeItemStackInputs(in); }
            @Override public List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> toItemStackList(Object o) { return Helpers.this.toItemStackList(o); }
            @Override public boolean isEquivalent(legacyconnector.v1_12_2.net.minecraft.item.ItemStack a, legacyconnector.v1_12_2.net.minecraft.item.ItemStack b) { return Helpers.this.isEquivalent(a, b); }
            @Override public String getUniqueIdentifierForStack(legacyconnector.v1_12_2.net.minecraft.item.ItemStack s) { return Helpers.this.getUniqueIdentifierForStack(s); }
            @Override public legacyconnector.v1_12_2.net.minecraft.item.ItemStack containsAnyStack(Iterable<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> l, Iterable<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> r) { return Helpers.this.containsAnyStack(l, r); }
        };

        // IJeiHelpers
        @Override public legacyconnector.v1_12_2.mezz.jei.api.IGuiHelper getGuiHelper() { return this; }
        @Override public legacyconnector.v1_12_2.mezz.jei.api.recipe.IStackHelper getStackHelper() { return STACK_HELPER; }
        @Override public legacyconnector.v1_12_2.mezz.jei.api.ingredients.IIngredientBlacklist getIngredientBlacklist() { return this; }
        @Override public legacyconnector.v1_12_2.mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper getRecipeTransferHandlerHelper() { return Jei1122Transfer.HELPER; }
        @Override public legacyconnector.v1_12_2.mezz.jei.api.recipe.IVanillaRecipeFactory getVanillaRecipeFactory() { return VanillaRecipes.FACTORY; }

        @Override
        public legacyconnector.v1_12_2.mezz.jei.api.IItemBlacklist getItemBlacklist() {
            return new legacyconnector.v1_12_2.mezz.jei.api.IItemBlacklist() {
                @Override public void addItemToBlacklist(legacyconnector.v1_12_2.net.minecraft.item.ItemStack s) { addIngredientToBlacklist(s); }
                @Override public void removeItemFromBlacklist(legacyconnector.v1_12_2.net.minecraft.item.ItemStack s) { removeIngredientFromBlacklist(s); }
                @Override public boolean isItemBlacklisted(legacyconnector.v1_12_2.net.minecraft.item.ItemStack s) { return isIngredientBlacklisted(s); }
            };
        }

        // IGuiHelper
        @Override
        public legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawableBuilder drawableBuilder(legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation rl, int u, int v, int w, int h) {
            return new Builder(rl, u, v, w, h);
        }

        @Override
        public IDrawableStatic createDrawable(legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation rl, int u, int v, int w, int h) {
            return new TextureDrawable(rl, u, v, w, h, 0, 0, 0, 0, 256, 256);
        }

        @Override
        public IDrawableStatic createDrawable(legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation rl, int u, int v, int w, int h, int pt, int pb, int pl, int pr) {
            return new TextureDrawable(rl, u, v, w, h, pt, pb, pl, pr, 256, 256);
        }

        @Override
        public IDrawableStatic createDrawable(legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation rl, int u, int v, int w, int h, int textureWidth, int textureHeight) {
            return new TextureDrawable(rl, u, v, w, h, 0, 0, 0, 0, textureWidth, textureHeight);
        }

        @Override
        public IDrawableAnimated createAnimatedDrawable(IDrawableStatic drawable, int ticksPerCycle, IDrawableAnimated.StartDirection direction, boolean inverted) {
            return animated(drawable, ticksPerCycle, direction, inverted);
        }

        @Override public IDrawableStatic getSlotDrawable() { return new SlotDrawable(); }
        @Override public IDrawableStatic createBlankDrawable(int w, int h) { return new BlankDrawable(w, h); }

        @Override
        public <V> IDrawable createDrawableIngredient(V ingredient) {
            return ingredient instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack s ? new ItemDrawable(s) : new BlankDrawable(16, 16);
        }

        @Override
        public legacyconnector.v1_12_2.mezz.jei.api.gui.ICraftingGridHelper createCraftingGridHelper(int firstInput, int output) {
            return new legacyconnector.v1_12_2.mezz.jei.api.gui.ICraftingGridHelper() {
                @Override
                public void setInputs(legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiItemStackGroup group, List<List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack>> input) {
                    int size = input == null ? 0 : input.size();
                    int side = size > 4 ? 3 : size > 1 ? 2 : 1;
                    setInputs(group, input, side, side);
                }

                @Override
                public void setInputs(legacyconnector.v1_12_2.mezz.jei.api.gui.IGuiItemStackGroup group, List<List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack>> input, int width, int height) {
                    if (input == null) return;
                    for (int i = 0; i < input.size(); i++) group.set(firstInput + craftingIndex(i, width, height), input.get(i));
                }
            };
        }

        /** JEI 4's placement of a recipe smaller than 3x3 in the grid. */
        static int craftingIndex(int i, int width, int height) {
            if (width == 1) return height == 3 || height == 2 ? i * 3 + 1 : 4;
            if (height == 1) return i + 3;
            if (width == 2) {
                int index = i;
                if (i > 1) {
                    index++;
                    if (i > 3) index++;
                }
                return index;
            }
            return height == 2 ? i + 3 : i;
        }

        @Override
        public ITickTimer createTickTimer(int ticksPerCycle, int maxValue, boolean countDown) {
            return new TickTimer(ticksPerCycle, maxValue, countDown);
        }

        // IStackHelper
        @Override
        public legacyconnector.v1_12_2.net.minecraft.item.ItemStack containsAnyStack(Iterable<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> lhs, Iterable<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> rhs) {
            if (lhs == null || rhs == null) return null;
            for (var l : lhs) {
                if (l == null || l.isEmpty()) continue;
                for (var r : rhs) if (r != null && !r.isEmpty() && isEquivalent(l, r)) return l;
            }
            return null;
        }

        @Override
        public List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getSubtypes(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
            List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> out = new ArrayList<>();
            if (stack != null && !stack.isEmpty()) out.add(stack);
            return out;
        }

        @Override
        public List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> getAllSubtypes(Iterable<?> stacks) {
            List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> out = new ArrayList<>();
            if (stacks != null) for (Object o : stacks) out.addAll(toItemStackList(o));
            return out;
        }

        @Override
        public List<List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack>> expandRecipeItemStackInputs(List<?> inputs) {
            List<List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack>> out = new ArrayList<>();
            if (inputs != null) for (Object o : inputs) out.add(toItemStackList(o));
            return out;
        }

        @Override
        public List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> toItemStackList(Object o) {
            List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> out = new ArrayList<>();
            if (o instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemStack s) {
                if (!s.isEmpty()) out.add(s);
            } else if (o instanceof legacyconnector.v1_12_2.net.minecraft.item.crafting.Ingredient i) {
                for (var s : i.getMatchingStacks()) if (s != null && !s.isEmpty()) out.add(s);
            } else if (o instanceof String ore) {
                out.addAll(legacyconnector.v1_12_2.net.minecraftforge.oredict.OreDictionary.getOres(ore));
            } else if (o instanceof Iterable<?> it) {
                for (Object e : it) out.addAll(toItemStackList(e));
            } else if (o instanceof Object[] array) {
                for (Object e : array) out.addAll(toItemStackList(e));
            }
            return out;
        }

        @Override
        public boolean isEquivalent(legacyconnector.v1_12_2.net.minecraft.item.ItemStack a, legacyconnector.v1_12_2.net.minecraft.item.ItemStack b) {
            if (a == b) return true;
            if (a == null || b == null) return false;
            return a.isItemEqual(b) && legacyconnector.v1_12_2.net.minecraft.item.ItemStack.areItemStackTagsEqual(a, b);
        }

        @Override
        public String getUniqueIdentifierForStack(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
            if (stack == null || stack.isEmpty()) return "";
            var name = stack.getItem().getRegistryName();
            return (name == null ? "" : name.toString()) + ":" + stack.getMetadata();
        }

        // IIngredientBlacklist
        @Override public <V> void addIngredientToBlacklist(V ingredient) { if (ingredient != null) BLACKLIST.add(ingredient); }
        @Override public <V> void removeIngredientFromBlacklist(V ingredient) { BLACKLIST.remove(ingredient); }
        @Override public <V> boolean isIngredientBlacklisted(V ingredient) { return BLACKLIST.contains(ingredient); }
    }

    /** JEI 4's DrawableBuilder. */
    static final class Builder implements legacyconnector.v1_12_2.mezz.jei.api.gui.IDrawableBuilder {
        private final legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation texture;
        private int u, v, w, h, texW = 256, texH = 256, pt, pb, pl, pr;

        Builder(legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation texture, int u, int v, int w, int h) {
            this.texture = texture;
            this.u = u;
            this.v = v;
            this.w = w;
            this.h = h;
        }

        @Override public Builder setTextureSize(int width, int height) { texW = width; texH = height; return this; }
        @Override public Builder addPadding(int top, int bottom, int left, int right) { pt = top; pb = bottom; pl = left; pr = right; return this; }

        @Override
        public Builder trim(int top, int bottom, int left, int right) {
            u += left;
            v += top;
            w -= left + right;
            h -= top + bottom;
            return this;
        }

        @Override
        public IDrawableStatic build() {
            return new TextureDrawable(texture, u, v, w, h, pt, pb, pl, pr, texW, texH);
        }

        @Override
        public IDrawableAnimated buildAnimated(int ticksPerCycle, IDrawableAnimated.StartDirection direction, boolean inverted) {
            return animated(build(), ticksPerCycle, direction, inverted);
        }

        @Override
        public IDrawableAnimated buildAnimated(ITickTimer timer, IDrawableAnimated.StartDirection direction) {
            return new AnimatedDrawable(build(), timer, direction);
        }
    }
}
