package org.kylepitcock.legacyconnector.v1_12_2.client;

import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;
import legacyconnector.v1_12_2.net.minecraft.client.gui.GuiMainMenu;
import legacyconnector.v1_12_2.net.minecraft.client.gui.GuiScreen;
import legacyconnector.v1_12_2.net.minecraft.client.gui.inventory.GuiContainer;
import legacyconnector.v1_12_2.net.minecraft.client.gui.inventory.GuiContainerCreative;
import legacyconnector.v1_12_2.net.minecraft.client.gui.inventory.GuiInventory;
import legacyconnector.v1_12_2.net.minecraft.client.gui.recipebook.GuiRecipeBook;
import legacyconnector.v1_12_2.net.minecraft.creativetab.CreativeTabs;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.inventory.Slot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.gui.ModernContainer1122;

/**
 * Legacy stand-ins for the game's own screens, typed as the 1.12.2 class each one replaces, so mods' screen event handlers that test
 * {@code instanceof GuiInventory}, {@code GuiContainerCreative}, {@code GuiContainer} or {@code GuiMainMenu} find them and read the
 * position, size, slots and recipe book of the modern screen. Other screens get the plain {@link ScreenEvents1122.View}.
 */
public final class ModernScreens1122 {
    private ModernScreens1122() {}

    static GuiScreen viewOf(Screen screen) {
        try {
            if (screen instanceof TitleScreen) return new MainMenuView(screen);
            if (screen instanceof net.minecraft.client.gui.screens.PauseScreen) return new PauseView(screen);
            if (screen instanceof net.minecraft.client.gui.screens.options.controls.ControlsScreen cs) return new ControlsView(cs);
            if (screen instanceof net.minecraft.client.gui.screens.worldselection.SelectWorldScreen ws) return new WorldSelectionView(ws);
            if (screen instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen) return new CreateWorldView(screen);
            if (screen instanceof net.minecraft.client.gui.screens.options.SoundOptionsScreen) return new SoundOptionsView(screen);
            if (screen instanceof net.minecraft.client.gui.screens.ChatScreen) return new ChatView(screen);
            if (screen instanceof CreativeModeInventoryScreen cs) return new CreativeView(cs);
            if (screen instanceof InventoryScreen is) return new InventoryView(is);
            if (screen instanceof net.minecraft.client.gui.screens.inventory.MerchantScreen ms) return new MerchantView(ms);
            if (screen instanceof net.minecraft.client.gui.screens.inventory.CraftingScreen cs) return new CraftingView(cs);
            if (screen instanceof net.minecraft.client.gui.screens.inventory.HopperScreen hs) return new HopperView(hs);
            if (screen instanceof net.minecraft.client.gui.screens.inventory.BrewingStandScreen bs) return new BrewingView(bs);
            if (screen instanceof net.minecraft.client.gui.screens.inventory.BeaconScreen bs) return new BeaconView(bs);
            if (screen instanceof AbstractContainerScreen<?> acs) return new ContainerView(acs);
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Gui").debug("No typed legacy view of {}: {}", screen.getClass().getName(), e.toString());
        }
        return new ScreenEvents1122.View(screen);
    }

    /** The modern create-world screen as GuiCreateWorld, which mods replace with their own. */
    public static final class CreateWorldView extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiCreateWorld implements ScreenEvents1122.Modern {
        private final java.lang.ref.WeakReference<Screen> modern;

        CreateWorldView(Screen modern) {
            super(null);
            this.modern = new java.lang.ref.WeakReference<>(modern);
            init(this, modern);
        }

        @Override
        public Screen mcc$modern() {
            return modern.get();
        }

        @Override
        public void mcc$sync() {
            Screen s = modern.get();
            if (s != null) setGuiSize(s.width, s.height);
        }
    }

    /** The modern sound options as GuiScreenOptionsSounds, which mods with their own volume sliders put a chooser in front of. */
    public static final class SoundOptionsView extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiScreenOptionsSounds implements ScreenEvents1122.Modern {
        private final java.lang.ref.WeakReference<Screen> modern;

        SoundOptionsView(Screen modern) {
            super(null, null);
            this.modern = new java.lang.ref.WeakReference<>(modern);
            init(this, modern);
        }

        @Override
        public Screen mcc$modern() {
            return modern.get();
        }

        @Override
        public void mcc$sync() {
            Screen s = modern.get();
            if (s != null) setGuiSize(s.width, s.height);
        }
    }

    /** The modern chat as GuiChat: mods ignore their keys while it is open (IC2's jetpack flew when its key was typed). */
    public static final class ChatView extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiChat implements ScreenEvents1122.Modern {
        private final java.lang.ref.WeakReference<Screen> modern;

        ChatView(Screen modern) {
            this.modern = new java.lang.ref.WeakReference<>(modern);
            init(this, modern);
            // mods that decorate the chat read its input field: an empty one stands in
            inputField = new legacyconnector.v1_12_2.net.minecraft.client.gui.GuiTextField(0, fontRenderer, 4, modern.height - 12, modern.width - 4, 12);
        }

        @Override
        public Screen mcc$modern() {
            return modern.get();
        }

        @Override
        public void mcc$sync() {
            Screen s = modern.get();
            if (s != null) setGuiSize(s.width, s.height);
        }
    }

    /** The world list a create-world screen was opened from (a new one when there is none: the first world). */
    static Screen worldListOf(Screen createWorld) {
        try {
            var field = net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.class.getDeclaredField("lastScreen");
            field.setAccessible(true);
            if (field.get(createWorld) instanceof net.minecraft.client.gui.screens.worldselection.SelectWorldScreen list) return list;
        } catch (ReflectiveOperationException | RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Gui").debug("No parent of the create-world screen: {}", e.toString());
        }
        return new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(new net.minecraft.client.gui.screens.TitleScreen());
    }

    private static EntityPlayer player() {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        return p != null && EntityBridge1122.wrap(p) instanceof EntityPlayer ep ? ep : null;
    }

    private static void init(GuiScreen view, Screen modern) {
        view.mcc$initView(Minecraft.getMinecraft(), modern.width, modern.height);
    }

    /** What the container stand-ins share: the modern screen's position and size, its slots and hovered slot. */
    private static final class Link implements GuiContainer.Host {
        private final java.lang.ref.WeakReference<AbstractContainerScreen<?>> modern;
        /** The creative stand-in keeps its own {@code GuiContainerCreative.ContainerCreative} (mods cast {@code inventorySlots} to it and edit {@code itemList}). */
        boolean keepContainer;

        Link(AbstractContainerScreen<?> modern) {
            this.modern = new java.lang.ref.WeakReference<>(modern);
        }

        AbstractContainerScreen<?> get() {
            return modern.get();
        }

        @Override
        public void mcc$renderContainer(int mouseX, int mouseY, float partialTicks) {
        }

        @Override
        public void mcc$renderTooltip(int mouseX, int mouseY) {
        }

        @Override
        public Slot mcc$hoveredSlot() {
            var s = modern.get();
            if (s == null || s.getSlotUnderMouse() == null) return null;
            var view = ModernContainer1122.of(s.getMenu());
            int i = s.getSlotUnderMouse().index;
            return i >= 0 && i < view.inventorySlots.size() ? view.inventorySlots.get(i) : null;
        }

        /** Copies the modern screen's state into the stand-in (called whenever the stand-in is handed to legacy code). */
        void sync(GuiContainer view) {
            var s = modern.get();
            if (s == null) return;
            view.setGuiSize(s.width, s.height);
            if (!keepContainer) view.inventorySlots = ModernContainer1122.of(s.getMenu());
            view.mcc$setSize(s.getXSize(), s.getYSize());
            view.mcc$setOrigin(s.getGuiLeft(), s.getGuiTop());
        }
    }

    /**
     * The modern world list as GuiWorldSelection: its {@code selectionList} mirrors the modern list's worlds (in the modern order),
     * position, scroll and selection, so mods that draw over the list or read its entries find them where the modern list has them.
     */
    public static final class WorldSelectionView extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiWorldSelection implements ScreenEvents1122.Modern {
        private final java.lang.ref.WeakReference<Screen> modern;

        WorldSelectionView(net.minecraft.client.gui.screens.worldselection.SelectWorldScreen modern) {
            super(null);
            this.modern = new java.lang.ref.WeakReference<>(modern);
            init(this, modern);
            mcc$sync();
        }

        @Override
        public Screen mcc$modern() {
            return modern.get();
        }

        @Override
        public void mcc$sync() {
            Screen s = modern.get();
            if (s == null) return;
            setGuiSize(s.width, s.height);
            if (prevScreen == null) {
                Object last = Fields1122.get(net.minecraft.client.gui.screens.worldselection.SelectWorldScreen.class, s, "lastScreen");
                if (last instanceof Screen ls) prevScreen = ScreenEvents1122.legacyOf(ls);
            }
            if (!(Fields1122.get(net.minecraft.client.gui.screens.worldselection.SelectWorldScreen.class, s, "list")
                    instanceof net.minecraft.client.gui.screens.worldselection.WorldSelectionList list)) return;
            int itemHeight = Fields1122.getInt(net.minecraft.client.gui.components.AbstractSelectionList.class, list, "itemHeight");
            var legacy = mcc$selectionList();
            if (legacy == null || legacy.top != list.getY() || legacy.bottom != list.getBottom() || legacy.width != s.width) {
                legacy = legacyconnector.v1_12_2.net.minecraft.client.gui.GuiListWorldSelection.mcc$mirror(this, Minecraft.getMinecraft(), s.width, s.height,
                        list.getY(), list.getBottom(), itemHeight > 0 ? itemHeight : 36);
                mcc$setSelectionList(legacy);
            }
            java.util.List<legacyconnector.v1_12_2.net.minecraft.world.storage.WorldSummary> worlds = new java.util.ArrayList<>();
            java.util.List<String> names = new java.util.ArrayList<>();
            int selected = -1;
            for (var entry : list.children()) {
                if (!(entry instanceof net.minecraft.client.gui.screens.worldselection.WorldSelectionList.WorldListEntry w)) continue;
                if (!(Fields1122.get(w.getClass(), w, "summary") instanceof net.minecraft.world.level.storage.LevelSummary summary)) continue;
                if (entry == list.getSelected()) selected = worlds.size();
                names.add(summary.getLevelId());
                worlds.add(summaryOf(summary));
            }
            if (!names.equals(legacy.mcc$fileNames())) legacy.mcc$setWorlds(worlds, Minecraft.getMinecraft().getSaveLoader());
            legacy.mcc$setSelected(selected);
            legacy.mcc$setScroll((float) list.getScrollAmount());
        }

        /** A legacy summary of a modern one (no disk access: the size on disk is not known). */
        private static legacyconnector.v1_12_2.net.minecraft.world.storage.WorldSummary summaryOf(net.minecraft.world.level.storage.LevelSummary s) {
            var data = new legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound();
            data.setString("LevelName", s.getLevelName());
            data.setLong("LastPlayed", s.getLastPlayed());
            data.setBoolean("hardcore", s.isHardcore());
            data.setBoolean("allowCommands", s.hasCommands());
            return new legacyconnector.v1_12_2.net.minecraft.world.storage.WorldSummary(new legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo(data),
                    s.getLevelId(), s.getLevelName(), 0L, s.requiresManualConversion());
        }
    }

    /** The modern controls screen as GuiControls; its parent is the stand-in of the screen it returns to. */
    public static final class ControlsView extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiControls implements ScreenEvents1122.Modern {
        private final java.lang.ref.WeakReference<Screen> modern;

        ControlsView(Screen modern) {
            super(null, Minecraft.mcc$get$gameSettings(Minecraft.getMinecraft()));
            this.modern = new java.lang.ref.WeakReference<>(modern);
            init(this, modern);
        }

        @Override
        public Screen mcc$modern() {
            return modern.get();
        }

        @Override
        public void mcc$sync() {
            Screen s = modern.get();
            if (s == null) return;
            setGuiSize(s.width, s.height);
            if (parentScreen == null) {
                Object last = Fields1122.get(net.minecraft.client.gui.screens.options.OptionsSubScreen.class, s, "lastScreen");
                if (last instanceof Screen ls) parentScreen = ScreenEvents1122.legacyOf(ls);
            }
        }
    }

    public static final class PauseView extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiIngameMenu implements ScreenEvents1122.Modern {
        private final java.lang.ref.WeakReference<Screen> modern;

        PauseView(Screen modern) {
            this.modern = new java.lang.ref.WeakReference<>(modern);
            init(this, modern);
        }

        @Override
        public Screen mcc$modern() {
            return modern.get();
        }

        @Override
        public void mcc$sync() {
            Screen s = modern.get();
            if (s != null) setGuiSize(s.width, s.height);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return true;
        }
    }

    public static final class MainMenuView extends GuiMainMenu implements ScreenEvents1122.Modern {
        private final java.lang.ref.WeakReference<Screen> modern;

        MainMenuView(Screen modern) {
            this.modern = new java.lang.ref.WeakReference<>(modern);
            init(this, modern);
        }

        @Override
        public Screen mcc$modern() {
            return modern.get();
        }

        @Override
        public void mcc$sync() {
            Screen s = modern.get();
            if (s != null) setGuiSize(s.width, s.height);
        }
    }

    public static class ContainerView extends GuiContainer implements ScreenEvents1122.Modern {
        private final Link link;

        ContainerView(AbstractContainerScreen<?> modern) {
            super(ModernContainer1122.of(modern.getMenu()));
            this.link = new Link(modern);
            init(this, modern);
            mcc$attach(link);
            link.sync(this);
        }

        @Override
        protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        }

        @Override
        public Screen mcc$modern() {
            return link.get();
        }

        @Override
        public void mcc$sync() {
            link.sync(this);
        }

        @Override
        public boolean doesGuiPauseGame() {
            Screen s = link.get();
            return s != null && s.isPauseScreen();
        }
    }

    public static final class InventoryView extends GuiInventory implements ScreenEvents1122.Modern {
        private final Link link;

        InventoryView(InventoryScreen modern) {
            super(player());
            this.link = new Link(modern);
            init(this, modern);
            mcc$attach(link);
            mcc$setRecipeBook(GuiRecipeBook.mcc$of(modern.getRecipeBookComponent()));
            link.sync(this);
        }

        @Override
        public Screen mcc$modern() {
            return link.get();
        }

        @Override
        public void mcc$sync() {
            link.sync(this);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }

    public static final class CreativeView extends GuiContainerCreative implements ScreenEvents1122.Modern {
        private final Link link;
        private final CreativeSearch search;

        CreativeView(CreativeModeInventoryScreen modern) {
            super(player());
            // Legacy callers may fetch CREATIVE_TAB_ARRAY before asking for the index.
            // Ensure the sentinel is already present in that array snapshot.
            UnknownCreativeTab.INSTANCE.getTabIndex();
            this.link = new Link(modern);
            this.link.keepContainer = true;
            ((GuiContainerCreative.ContainerCreative) inventorySlots).mcc$attachModern(modern.getMenu(), new CreativeItems(modern.getMenu().items));
            this.search = new CreativeSearch(modern);
            mcc$setSearchField(search);
            init(this, modern);
            mcc$attach(link);
            link.sync(this);
        }

        /** The legacy index of the selected tab, or a distinct stand-in for a modern-only tab. */
        @Override
        public int getSelectedTabIndex() {
            int index = legacyIndex(selectedTab());
            return index >= 0 ? index : UnknownCreativeTab.INSTANCE.getTabIndex();
        }

        @Override
        public Screen mcc$modern() {
            return link.get();
        }

        @Override
        public void mcc$sync() {
            link.sync(this);
            search.sync();
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }

    /** A modern-only creative tab is distinct from every actual 1.12 tab. */
    private static final class UnknownCreativeTab {
        static final CreativeTabs INSTANCE = new CreativeTabs("legacyconnector_unknown_modern_tab");
    }

    /** Legacy list operations act directly on the native creative menu's results. */
    private static final class CreativeItems extends legacyconnector.v1_12_2.net.minecraft.util.NonNullList<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> {
        private final java.util.List<net.minecraft.world.item.ItemStack> items;

        CreativeItems(java.util.List<net.minecraft.world.item.ItemStack> items) {
            this.items = items;
        }

        @Override public int size() { return items.size(); }
        @Override public legacyconnector.v1_12_2.net.minecraft.item.ItemStack get(int index) {
            return org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.view(items.get(index));
        }
        @Override public legacyconnector.v1_12_2.net.minecraft.item.ItemStack set(int index, legacyconnector.v1_12_2.net.minecraft.item.ItemStack value) {
            return org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(items.set(index, org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.toModern(java.util.Objects.requireNonNull(value))));
        }
        @Override public void add(int index, legacyconnector.v1_12_2.net.minecraft.item.ItemStack value) {
            items.add(index, org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.toModern(java.util.Objects.requireNonNull(value)));
        }
        @Override public legacyconnector.v1_12_2.net.minecraft.item.ItemStack remove(int index) {
            return org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(items.remove(index));
        }
        @Override public void clear() { items.clear(); }
    }

    /** A 1.12 GuiTextField view of the actual modern creative search widget. */
    private static final class CreativeSearch extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiTextField {
        private final java.lang.ref.WeakReference<CreativeModeInventoryScreen> screen;
        private static volatile java.lang.reflect.Field searchBoxField;

        CreativeSearch(CreativeModeInventoryScreen screen) {
            super(0, null, 0, 0, 80, 9);
            this.screen = new java.lang.ref.WeakReference<>(screen);
        }

        private net.minecraft.client.gui.components.EditBox box() {
            CreativeModeInventoryScreen current = screen.get();
            if (current == null) return null;
            try {
                var f = searchBoxField;
                if (f == null) {
                    f = CreativeModeInventoryScreen.class.getDeclaredField("searchBox");
                    f.setAccessible(true);
                    searchBoxField = f;
                }
                return (net.minecraft.client.gui.components.EditBox) f.get(current);
            } catch (ReflectiveOperationException | RuntimeException e) {
                return null;
            }
        }

        void sync() {
            var box = box();
            if (box == null) return;
            x = box.getX(); y = box.getY(); width = box.getWidth(); height = box.getHeight();
        }

        @Override public String getText() {
            var box = box();
            return box == null ? super.getText() : box.getValue();
        }

        @Override public void setText(String value) {
            var box = box();
            if (box == null) super.setText(value);
            else box.setValue(value == null ? "" : value);
        }
    }

    public static final class CraftingView extends legacyconnector.v1_12_2.net.minecraft.client.gui.inventory.GuiCrafting implements ScreenEvents1122.Modern {
        private final Link link;

        CraftingView(AbstractContainerScreen<?> modern) {
            super(null, null);
            this.link = new Link(modern);
            init(this, modern);
            mcc$attach(link);
            if (modern instanceof net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener r) mcc$setRecipeBook(GuiRecipeBook.mcc$of(r.getRecipeBookComponent()));
            link.sync(this);
        }

        @Override
        public Screen mcc$modern() {
            return link.get();
        }

        @Override
        public void mcc$sync() {
            link.sync(this);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }

    public static final class HopperView extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiHopper implements ScreenEvents1122.Modern {
        private final Link link;

        HopperView(AbstractContainerScreen<?> modern) {
            super(null, null);
            this.link = new Link(modern);
            init(this, modern);
            mcc$attach(link);
            link.sync(this);
        }

        @Override
        public Screen mcc$modern() {
            return link.get();
        }

        @Override
        public void mcc$sync() {
            link.sync(this);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }

    public static final class BrewingView extends legacyconnector.v1_12_2.net.minecraft.client.gui.inventory.GuiBrewingStand implements ScreenEvents1122.Modern {
        private final Link link;

        BrewingView(AbstractContainerScreen<?> modern) {
            super(null, null);
            this.link = new Link(modern);
            init(this, modern);
            mcc$attach(link);
            link.sync(this);
        }

        @Override
        public Screen mcc$modern() {
            return link.get();
        }

        @Override
        public void mcc$sync() {
            link.sync(this);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }

    public static final class BeaconView extends legacyconnector.v1_12_2.net.minecraft.client.gui.inventory.GuiBeacon implements ScreenEvents1122.Modern {
        private final Link link;

        BeaconView(AbstractContainerScreen<?> modern) {
            super(null, null);
            this.link = new Link(modern);
            init(this, modern);
            mcc$attach(link);
            link.sync(this);
        }

        @Override
        public Screen mcc$modern() {
            return link.get();
        }

        @Override
        public void mcc$sync() {
            link.sync(this);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }

    public static final class MerchantView extends legacyconnector.v1_12_2.net.minecraft.client.gui.GuiMerchant implements ScreenEvents1122.Modern {
        private final Link link;

        MerchantView(net.minecraft.client.gui.screens.inventory.MerchantScreen modern) {
            super(null, legacyconnector.v1_12_2.net.minecraft.client.gui.GuiMerchant.mcc$clientMerchant(modern.getMenu(), modern.getTitle()), null);
            this.link = new Link(modern);
            init(this, modern);
            mcc$attach(link);
            link.sync(this);
        }

        @Override
        public Screen mcc$modern() {
            return link.get();
        }

        @Override
        public void mcc$sync() {
            link.sync(this);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }

    private static java.lang.reflect.Field selectedTabField;

    private static net.minecraft.world.item.CreativeModeTab selectedTab() {
        try {
            if (selectedTabField == null) {
                var f = CreativeModeInventoryScreen.class.getDeclaredField("selectedTab");
                f.setAccessible(true);
                selectedTabField = f;
            }
            return (net.minecraft.world.item.CreativeModeTab) selectedTabField.get(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** The legacy tab a modern tab stands for: the vanilla groups by their 1.12 names, the mods' tabs by the id the bridge gave them. */
    static int legacyIndex(net.minecraft.world.item.CreativeModeTab tab) {
        if (tab == null) return -1;
        var key = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab);
        if (key == null) return -1;
        String label = switch (key.toString()) {
            case "minecraft:building_blocks" -> "buildingBlocks";
            case "minecraft:functional_blocks", "minecraft:colored_blocks", "minecraft:natural_blocks" -> "decorations";
            case "minecraft:redstone_blocks" -> "redstone";
            case "minecraft:food_and_drinks" -> "food";
            case "minecraft:tools_and_utilities" -> "tools";
            case "minecraft:combat" -> "combat";
            case "minecraft:ingredients", "minecraft:spawn_eggs" -> "misc";
            case "minecraft:search" -> "search";
            default -> null;
        };
        java.util.List<CreativeTabs> tabs;
        synchronized (CreativeTabs.mcc$TABS) {
            tabs = new java.util.ArrayList<>(CreativeTabs.mcc$TABS);
        }
        for (CreativeTabs t : tabs) {
            if (t == null || t.getTabLabel() == null) continue;
            if (label != null) {
                if (label.equals(t.getTabLabel())) return t.getTabIndex();
            } else if (key.getNamespace().equals("legacyconnector")
                    && key.getPath().equals("legacy12_" + org.kylepitcock.legacyconnector.core.Ids.normalizePath(t.getTabLabel()).replace('/', '_').replace('.', '_'))) {
                return t.getTabIndex();
            }
        }
        return -1;
    }
}
