package org.kylepitcock.legacyconnector.compat.jei;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.codechicken.nei.recipe.TemplateRecipeHandler;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.kylepitcock.legacyconnector.compat.nei.NeiBridge;
import org.kylepitcock.legacyconnector.compat.nei.RecipeScreen;

/**
 * NEI -> JEI bridge, JEI half: every legacy NEI recipe handler becomes a JEI category showing its recipes as NEI drew them
 * (the handler's own {@code drawBackground}/{@code drawForeground}: machine picture, gauges, progress bars, text), with the
 * item slots where the handler put them. Items hidden through NEI are hidden.
 */
@JeiPlugin
public final class LegacyConnectorJeiPlugin implements IModPlugin {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/NEI");
    private static final int WIDTH = 166;
    /** NEI's recipe area: two recipes of 65 pixels a page; a handler showing one recipe a page has the height of both. */
    private static final int HEIGHT = 65;
    /** Handlers whose drawing threw (logged once each). */
    private static final java.util.Set<Class<?>> DRAW_FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<Class<?>> TOOLTIP_FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final List<Category> categories = new ArrayList<>();

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("legacyconnector", "nei_bridge");
    }

    /**
     * Legacy items of one kind often differ only in their NBT (a filled bucket, a configured part): without this JEI
     * collapses them into one ingredient and reports the rest as duplicates. In the ingredient list the NBT tells them
     * apart; when matching recipes only the legacy metadata does, so changing NBT (charge, damage) cannot break a lookup.
     */
    @Override
    public void registerItemSubtypes(mezz.jei.api.registration.ISubtypeRegistration registration) {
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (!(item instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyItemHolder)) continue;
            registration.registerSubtypeInterpreter(item, (stack, context) -> {
                StringBuilder data = new StringBuilder();
                Integer meta = stack.get(org.kylepitcock.legacyconnector.core.data.CompatComponents.legacyMeta());
                if (meta != null) data.append('#').append(meta);
                if (context == mezz.jei.api.ingredients.subtypes.UidContext.Ingredient) {
                    var custom = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                    if (custom != null && !custom.isEmpty()) data.append(custom.copyTag());
                }
                return data.isEmpty() ? mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter.NONE : data.toString();
            });
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        NeiBridge.loadConfigs();
        categories.clear();
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        for (TemplateRecipeHandler handler : NeiBridge.templateHandlers()) {
            List<NeiBridge.Recipe> recipes = NeiBridge.recipes(handler);
            String path = "nei_" + handler.getClass().getName().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
            // under the mod's namespace (JEI names a category's mod after it), with the mod's machine as icon and catalyst
            NeiBridge.Presentation shown = NeiBridge.present(handler, recipes);
            RecipeType<NeiBridge.Recipe> type = RecipeType.create(shown.namespace(), path, NeiBridge.Recipe.class);
            net.minecraft.world.item.ItemStack iconStack = !shown.catalysts().isEmpty() ? shown.catalysts().get(0)
                    : !recipes.isEmpty() && !recipes.get(0).outputs().isEmpty() && !recipes.get(0).outputs().get(0).stacks().isEmpty()
                    ? recipes.get(0).outputs().get(0).stacks().get(0)
                    : new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CRAFTING_TABLE);
            IDrawable icon = gui.createDrawableItemStack(iconStack);
            categories.add(new Category(type, Component.literal(shown.title()), height(handler, recipes), icon, recipes, handler, shown.catalysts()));
        }
        if (!categories.isEmpty()) registration.addRecipeCategories(categories.toArray(new IRecipeCategory[0])); // JEI rejects an empty list
    }

    private static int height(TemplateRecipeHandler handler, List<NeiBridge.Recipe> recipes) {
        int height = HEIGHT;
        try {
            if (handler.recipiesPerPage() <= 1) height = 2 * HEIGHT;
        } catch (RuntimeException | LinkageError e) {
            // use the standard recipe height
        }
        // Extra output rows need room for their slots and the labels a handler draws underneath them.
        for (NeiBridge.Recipe recipe : recipes) {
            for (NeiBridge.Slot slot : recipe.inputs()) height = Math.max(height, slot.y() + 28);
            for (NeiBridge.Slot slot : recipe.outputs()) height = Math.max(height, slot.y() + 28);
            for (NeiBridge.Slot slot : recipe.others()) height = Math.max(height, slot.y() + 28);
        }
        return height;
    }

    /** The machines that run each category's recipes (JEI lists them beside the category and under the machine's uses). */
    @Override
    public void registerRecipeCatalysts(mezz.jei.api.registration.IRecipeCatalystRegistration registration) {
        for (Category c : categories) {
            for (net.minecraft.world.item.ItemStack catalyst : c.catalysts) {
                try {
                    registration.addRecipeCatalyst(catalyst, c.type);
                } catch (RuntimeException e) {
                    LOG.debug("JEI refused catalyst {} of {}: {}", catalyst, c.type.getUid(), e.toString());
                }
            }
        }
        // legacy workbenches (automatic, advanced) craft the crafting-table recipes: their uses list them, as a crafting table's do
        try {
            for (net.minecraft.world.item.ItemStack station : org.kylepitcock.legacyconnector.v1_7_10.bridge.CraftingStations.find(
                    legacyconnector.v1_7_10.codechicken.nei.ItemList.items)) {
                registration.addRecipeCatalyst(station, mezz.jei.api.constants.RecipeTypes.CRAFTING);
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Could not list the legacy crafting stations: {}", e.toString());
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (Category c : categories) if (!c.recipes.isEmpty()) registration.addRecipes(c.type, c.recipes);
    }

    /** NEI asked its handlers per item ("recipes of this", "uses of this"); JEI does the same through this plugin. */
    @Override
    public void registerAdvanced(mezz.jei.api.registration.IAdvancedRegistration registration) {
        registration.addRecipeManagerPlugin(new mezz.jei.api.recipe.advanced.IRecipeManagerPlugin() {
            @Override
            public <V> List<RecipeType<?>> getRecipeTypes(mezz.jei.api.recipe.IFocus<V> focus) {
                List<RecipeType<?>> out = new ArrayList<>();
                if (focus.getRole() != RecipeIngredientRole.INPUT && focus.getRole() != RecipeIngredientRole.OUTPUT) return out;
                for (Category c : categories) if (!lookupFor(c, focus).isEmpty()) out.add(c.type);
                return out;
            }

            @Override
            @SuppressWarnings("unchecked")
            public <T, V> List<T> getRecipes(IRecipeCategory<T> category, mezz.jei.api.recipe.IFocus<V> focus) {
                if (!(category instanceof Category c)) return List.of();
                if (focus.getRole() != RecipeIngredientRole.INPUT && focus.getRole() != RecipeIngredientRole.OUTPUT) return List.of();
                return (List<T>) lookupFor(c, focus);
            }

            @Override
            public <T> List<T> getRecipes(IRecipeCategory<T> category) {
                return List.of();
            }
        });
    }

    /** The handler's lookup for the focused item or fluid. */
    private static List<NeiBridge.Recipe> lookupFor(Category c, mezz.jei.api.recipe.IFocus<?> focus) {
        boolean usage = focus.getRole() == RecipeIngredientRole.INPUT;
        Object value = focus.getTypedValue().getIngredient();
        if (value instanceof net.neoforged.neoforge.fluids.FluidStack fluid) return NeiBridge.lookupFluid(c.handler, fluid, usage);
        net.minecraft.world.item.ItemStack stack = stackOf(focus);
        return stack == null ? List.of() : lookupBeyondRegistered(c, stack, usage);
    }

    /** The handler's item lookup minus the recipes JEI lists itself from the category's registered recipes (those would show twice). */
    private static List<NeiBridge.Recipe> lookupBeyondRegistered(Category c, net.minecraft.world.item.ItemStack stack, boolean usage) {
        return NeiBridge.withoutRegistered(NeiBridge.lookup(c.handler, stack, usage), c.recipes, stack, usage);
    }

    private static net.minecraft.world.item.ItemStack stackOf(mezz.jei.api.recipe.IFocus<?> focus) {
        Object value = focus.getTypedValue().getIngredient();
        return value instanceof net.minecraft.world.item.ItemStack s ? s : null;
    }

    /** JEI keeps its item list out of the side tabs that open over it: what a mod's NEI handler hides, and what the GUI drew beside itself. */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(org.kylepitcock.legacyconnector.v1_7_10.client.LegacyContainerScreen.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<org.kylepitcock.legacyconnector.v1_7_10.client.LegacyContainerScreen>() {
                    @Override
                    public List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(org.kylepitcock.legacyconnector.v1_7_10.client.LegacyContainerScreen screen) {
                        List<net.minecraft.client.renderer.Rect2i> out = new ArrayList<>();
                        if (screen.legacy() == null) return out;
                        for (int[] a : NeiBridge.hiddenPanelAreas(screen.legacy(), screen.getGuiLeft(), screen.getXSize(), screen.width, screen.height)) {
                            out.add(new net.minecraft.client.renderer.Rect2i(a[0], a[1], a[2], a[3]));
                        }
                        for (int[] a : screen.sidePanelAreas()) out.add(new net.minecraft.client.renderer.Rect2i(a[0], a[1], a[2], a[3]));
                        return out;
                    }
                });
        // screens with their own copy of GuiContainer (Forestry's) open their ledgers over the list too
        registration.addGuiContainerHandler(org.kylepitcock.legacyconnector.v1_7_10.client.LegacyHostedScreen.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<org.kylepitcock.legacyconnector.v1_7_10.client.LegacyHostedScreen>() {
                    @Override
                    public List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(org.kylepitcock.legacyconnector.v1_7_10.client.LegacyHostedScreen screen) {
                        List<net.minecraft.client.renderer.Rect2i> out = new ArrayList<>();
                        for (int[] a : screen.sidePanelAreas()) out.add(new net.minecraft.client.renderer.Rect2i(a[0], a[1], a[2], a[3]));
                        return out;
                    }
                });
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        List<net.minecraft.world.item.ItemStack> hidden = NeiBridge.hiddenItems();
        if (!hidden.isEmpty()) runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hidden);
    }

    private record Category(RecipeType<NeiBridge.Recipe> type, Component title, int height, IDrawable icon,
                            List<NeiBridge.Recipe> recipes, TemplateRecipeHandler handler,
                            List<net.minecraft.world.item.ItemStack> catalysts) implements IRecipeCategory<NeiBridge.Recipe> {
        @Override
        public RecipeType<NeiBridge.Recipe> getRecipeType() {
            return type;
        }

        @Override
        public ResourceLocation getRegistryName(NeiBridge.Recipe recipe) {
            return recipe.id();
        }

        @Override
        public Component getTitle() {
            return title;
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return height;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, NeiBridge.Recipe recipe, IFocusGroup focuses) {
            for (NeiBridge.Slot s : recipe.inputs()) slot(builder, RecipeIngredientRole.INPUT, s);
            for (NeiBridge.Slot s : recipe.outputs()) slot(builder, RecipeIngredientRole.OUTPUT, s);
            for (NeiBridge.Slot s : recipe.others()) slot(builder, RecipeIngredientRole.RENDER_ONLY, s);
        }

        private static void slot(IRecipeLayoutBuilder builder, RecipeIngredientRole role, NeiBridge.Slot s) {
            var slot = builder.addSlot(role, s.x(), s.y());
            if (!s.stacks().isEmpty()) slot.addItemStacks(s.stacks());
            if (!s.fluids().isEmpty()) {
                slot.addIngredients(mezz.jei.api.neoforge.NeoForgeTypes.FLUID_STACK, s.fluids());
                slot.setFluidRenderer(Math.max(1000, s.fluids().get(0).getAmount()), false, 16, 16);
            }
        }

        /**
         * NEI asked a handler for tooltip lines while the mouse was over its recipe ({@code handleTooltip(gui, lines, recipe)}: the energy
         * gauge of a machine says how much it holds). The handler gets a stand-in for its recipe screen holding the mouse in the recipe's
         * frame (see {@link RecipeScreen}).
         */
        @Override
        public List<Component> getTooltipStrings(NeiBridge.Recipe recipe, IRecipeSlotsView slots, double mouseX, double mouseY) {
            TemplateRecipeHandler h = recipe.handler();
            if (h == null) return List.of();
            try {
                List<String> tips = new RecipeScreen(h, (int) Math.floor(mouseX), (int) Math.floor(mouseY)).getTooltip(h, recipe.index());
                if (tips == null || tips.isEmpty()) return List.of();
                List<Component> out = new ArrayList<>(tips.size());
                for (String line : tips) out.add(Component.literal(line));
                return out;
            } catch (RuntimeException | LinkageError e) {
                if (TOOLTIP_FAILED.add(h.getClass())) LOG.warn("NEI handler {} failed to give a tooltip: {}", h.getClass().getName(), e.toString());
                return List.of();
            }
        }

        /**
         * NEI's GuiRecipe translated to the recipe's origin and called the handler's {@code drawBackground(i)} and
         * {@code drawForeground(i)} (which binds the GUI texture and calls {@code drawExtras(i)}); JEI's pose is at the same
         * origin here. They run as legacy GUI drawing (GL11, Tessellator, texture binds through the legacy render context), so
         * handlers that bind their texture themselves (DragonAPI's {@code ReikaTextureHelper}, raw GL ids) draw as in their
         * machine GUIs. NEI advanced {@code cycleticks} every tick: progress bars animate from the clock.
         */
        @Override
        public void draw(NeiBridge.Recipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            TemplateRecipeHandler h = recipe.handler();
            if (h == null) return;
            h.cycleticks = (int) (net.minecraft.Util.getMillis() / 50L);
            org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.beginGui(graphics);
            try {
                h.drawBackground(recipe.index());
                h.drawForeground(recipe.index());
            } catch (RuntimeException | LinkageError e) {
                if (DRAW_FAILED.add(h.getClass())) LOG.warn("NEI handler {} failed to draw a recipe: {}", h.getClass().getName(), e.toString());
            } finally {
                org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.end();
            }
        }
    }
}
