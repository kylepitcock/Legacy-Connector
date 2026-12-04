package legacyconnector.v1_7_10.net.minecraft.creativetab;

import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.CreativeTabBridge;

/**
 * Vanilla legacy tabs map onto the modern vanilla tabs; every mod-created tab becomes a modern creative tab
 * registered by {@link CreativeTabBridge}.
 */
public abstract class CreativeTabs {
    public static CreativeTabs[] creativeTabArray = new CreativeTabs[12];
    public static final CreativeTabs tabBlock = new Vanilla(0, "buildingBlocks", "building_blocks");
    public static final CreativeTabs tabDecorations = new Vanilla(1, "decorations", "functional_blocks");
    public static final CreativeTabs tabRedstone = new Vanilla(2, "redstone", "redstone_blocks");
    public static final CreativeTabs tabTransport = new Vanilla(3, "transportation", "tools_and_utilities");
    public static final CreativeTabs tabMisc = new Vanilla(4, "misc", "ingredients");
    public static final CreativeTabs tabAllSearch = new Vanilla(5, "search", "search").setBackgroundImageName("item_search.png");
    public static final CreativeTabs tabFood = new Vanilla(6, "food", "food_and_drinks");
    public static final CreativeTabs tabTools = new Vanilla(7, "tools", "tools_and_utilities");
    public static final CreativeTabs tabCombat = new Vanilla(8, "combat", "combat");
    public static final CreativeTabs tabBrewing = new Vanilla(9, "brewing", "food_and_drinks");
    public static final CreativeTabs tabMaterials = new Vanilla(10, "materials", "ingredients");
    public static final CreativeTabs tabInventory = new Vanilla(11, "inventory", "inventory").setBackgroundImageName("inventory.png").setNoScrollbar().setNoTitle();

    private final int tabIndex;
    private final String tabLabel;
    private String backgroundImageName = "items.png";
    private boolean hasScrollbar = true;
    private boolean drawTitle = true;
    private ItemStack iconItemStack;

    public CreativeTabs(String label) {
        this(getNextID(), label);
    }

    public CreativeTabs(int index, String label) {
        if (index >= creativeTabArray.length) {
            CreativeTabs[] tmp = new CreativeTabs[index + 1];
            System.arraycopy(creativeTabArray, 0, tmp, 0, creativeTabArray.length);
            creativeTabArray = tmp;
        }
        this.tabIndex = index;
        this.tabLabel = label;
        creativeTabArray[index] = this;
        if (!(this instanceof Vanilla)) {
            try {
                CreativeTabBridge.onTabCreated(this);
            } catch (LinkageError e) {
                // A coremod transformer's class loader serves this class unrelocated (a mod class the transformer initialises builds its tab there), so the bridge's
                // relocated signature does not match: such a tab is a throwaway of the translation and needs no registration.
            }
        }
    }

    private legacyconnector.v1_7_10.net.minecraft.enchantment.EnumEnchantmentType[] relevantEnchantmentTypes = new legacyconnector.v1_7_10.net.minecraft.enchantment.EnumEnchantmentType[0];

    public CreativeTabs setRelevantEnchantmentTypes(legacyconnector.v1_7_10.net.minecraft.enchantment.EnumEnchantmentType... types) {
        relevantEnchantmentTypes = types;
        return this;
    }

    /** The SRG name of {@link #getRelevantEnchantmentTypes} (1.7.10's mappings name it {@code getRelevantEnchantmentTypes}); shim code still calls this one. */
    public legacyconnector.v1_7_10.net.minecraft.enchantment.EnumEnchantmentType[] func_111225_m() {
        return getRelevantEnchantmentTypes();
    }

    public legacyconnector.v1_7_10.net.minecraft.enchantment.EnumEnchantmentType[] getRelevantEnchantmentTypes() {
        return relevantEnchantmentTypes;
    }

    /** {@code func_111226_a}: whether enchanted books of this enchantment type belong in this tab. */
    public boolean func_111226_a(legacyconnector.v1_7_10.net.minecraft.enchantment.EnumEnchantmentType type) {
        if (relevantEnchantmentTypes == null) return false;
        for (legacyconnector.v1_7_10.net.minecraft.enchantment.EnumEnchantmentType t : relevantEnchantmentTypes) if (t == type) return true;
        return false;
    }

    /** Adds one max-level enchanted book per enchantment whose type is one of the given types (the creative screen's tab fill). */
    public void addEnchantmentBooksToList(List list, legacyconnector.v1_7_10.net.minecraft.enchantment.EnumEnchantmentType... types) {
        if (types == null) return;
        for (legacyconnector.v1_7_10.net.minecraft.enchantment.Enchantment e : legacyconnector.v1_7_10.net.minecraft.enchantment.Enchantment.enchantmentsList) {
            if (e == null || e.type == null) continue;
            boolean relevant = false;
            for (legacyconnector.v1_7_10.net.minecraft.enchantment.EnumEnchantmentType t : types) if (t == e.type) relevant = true;
            if (!relevant) continue;
            list.add(legacyconnector.v1_7_10.net.minecraft.init.Items.enchanted_book.getEnchantedItemStack(
                    new legacyconnector.v1_7_10.net.minecraft.enchantment.EnchantmentData(e, e.getMaxLevel())));
        }
    }

    public static int getNextID() {
        return creativeTabArray.length;
    }

    /** Width of the search box of a tab that has one. */
    public int getSearchbarWidth() {
        return 89;
    }

    public int getTabIndex() {
        return tabIndex;
    }

    public String getTabLabel() {
        return tabLabel;
    }

    /** The title key (1.7.10 returned the key; the creative screen translated it, so overrides may return a plain name). */
    public String getTranslatedTabLabel() {
        return "itemGroup." + getTabLabel();
    }

    public ItemStack getIconItemStack() {
        if (iconItemStack == null) {
            Item item = getTabIconItem();
            iconItemStack = new ItemStack(item == null ? Item.getItemById(1) : item, 1, getIconItemDamage());
        }
        return iconItemStack;
    }

    public abstract Item getTabIconItem();

    public int getIconItemDamage() {
        return 0;
    }

    public String getBackgroundImageName() {
        return backgroundImageName;
    }

    public CreativeTabs setBackgroundImageName(String name) {
        backgroundImageName = name;
        return this;
    }

    public boolean drawInForegroundOfTab() {
        return drawTitle;
    }

    public CreativeTabs setNoTitle() {
        drawTitle = false;
        return this;
    }

    public boolean shouldHidePlayerInventory() {
        return hasScrollbar;
    }

    public CreativeTabs setNoScrollbar() {
        hasScrollbar = false;
        return this;
    }

    public int getTabColumn() {
        return tabIndex > 11 ? ((tabIndex - 12) % 10) % 5 : tabIndex % 6;
    }

    public boolean isTabInFirstRow() {
        return tabIndex > 11 ? ((tabIndex - 12) % 10) < 5 : tabIndex < 6;
    }

    public int getTabPage() {
        return tabIndex > 11 ? ((tabIndex - 12) / 10) + 1 : 0;
    }

    public boolean hasSearchBar() {
        return tabIndex == 5;
    }

    /** Fills {@code list} with every item stack that should appear in this tab. */
    public void displayAllReleventItems(List list) {
        java.util.List<Item> listed = new java.util.ArrayList<>();
        for (Object o : Item.itemRegistry) {
            Item item = (Item) o;
            if (item == null) continue;
            if (item.getCreativeTab() == this || listsIn(item)) listed.add(item);
        }
        // 1.7.10 walked the registry by numeric id: a mod's blocks (ids below 4096) came first, then its items, each in the order
        // registered. Registration order alone mixed them as the mod happened to register
        listed.sort(java.util.Comparator.comparingInt(CreativeTabs::mcc$order));
        for (Item item : listed) item.getSubItems(item, this, list);
    }

    private static int mcc$order(Item item) {
        int id = org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge.idOf(item);
        return id < 0 ? Integer.MAX_VALUE : id;
    }

    /**
     * Forge's multi-tab hook: an item whose {@code getCreativeTabs()} names this tab is listed in it too (RedPower's ItemMicro is one item
     * for wires, covers and tubes, listed in three tabs). Asked only of items that override the hook.
     */
    private boolean listsIn(Item item) {
        try {
            if (!item.mcc$overridesCreativeTabs()) return false;
            for (CreativeTabs t : item.getCreativeTabs()) if (t == this) return true;
        } catch (RuntimeException | LinkageError e) {
            // a hook that needs the game: the item stays in its own tab only
        }
        return false;
    }

    /** Modern vanilla tab id ({@code minecraft:building_blocks}) for the built-in legacy tabs. */
    public String mcc$vanillaTab() {
        return null;
    }

    static final class Vanilla extends CreativeTabs {
        private final String modern;

        Vanilla(int index, String label, String modern) {
            super(index, label);
            this.modern = modern;
        }

        @Override
        public Item getTabIconItem() {
            return null;
        }

        @Override
        public String mcc$vanillaTab() {
            return modern;
        }
    }
}
