package org.kylepitcock.legacyconnector.v1_7_10.gui;

import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.inventory.Container;
import legacyconnector.v1_7_10.net.minecraft.inventory.ICrafting;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.GuiBridge;

/**
 * Modern menu hosting a 1.7.10 {@link Container}. Clicking, dragging and slot syncing are done by modern code
 * through {@link LegacySlot}s; shift-click, validity, closing and progress bars call the legacy container.
 */
public class LegacyMenu extends AbstractContainerMenu {
    private final Container legacy;
    /** Client only: the legacy GuiContainer this menu was created for. */
    private final Object clientGui;
    private final Player player;
    private boolean crafterAdded;
    /** Whether the legacy container class overrides slotClick: every click then goes through it (it may swallow or rewrite them). */
    private final boolean overridesSlotClick;
    private boolean inSlotClick;
    /** The container comes from a Minecraft 1.4.7 (or 1.2.5) mod: its slotClick knows only the click modes 0 to 3. */
    private final boolean preDragEra;

    public LegacyMenu(MenuType<?> type, int windowId, Inventory playerInventory, Container legacy, Object clientGui) {
        super(type, windowId);
        this.legacy = legacy;
        this.clientGui = clientGui;
        this.player = playerInventory.player;
        this.overridesSlotClick = org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.overrides(legacy, "slotClick", int.class, int.class, int.class, EntityPlayer.class);
        this.preDragEra = isPreDragEraClass(legacy.getClass());
        legacy.windowId = windowId;
        legacy.mcc$menu = this;
        for (Object o : legacy.inventorySlots) addSlot(new LegacySlot((legacyconnector.v1_7_10.net.minecraft.inventory.Slot) o));
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        boolean outermost = !inClick;
        inClick = true;
        try {
            runClick(slotId, button, type, player);
        } finally {
            if (outermost) {
                inClick = false;
                dropEmptiedStacks(player);
            }
        }
    }

    private boolean inClick;

    /**
     * A stack a click used up stays behind as a stack of size 0. Modern screens draw it as nothing and the server, which sees it as empty
     * too, never resends the slot; but a mod GUI that draws slots and the mouse stack itself gets the legacy view of it and draws its icon
     * without a count (a ghost item). The player's own slots and the mouse stack are emptied properly once the click is over.
     */
    private void dropEmptiedStacks(Player player) {
        if (isEmptied(getCarried())) setCarried(net.minecraft.world.item.ItemStack.EMPTY);
        var items = player.getInventory().items;
        for (int i = 0; i < items.size(); i++) {
            if (isEmptied(items.get(i))) items.set(i, net.minecraft.world.item.ItemStack.EMPTY);
        }
    }

    private static boolean isEmptied(net.minecraft.world.item.ItemStack stack) {
        return stack != net.minecraft.world.item.ItemStack.EMPTY && stack.isEmpty();
    }

    private void runClick(int slotId, int button, ClickType type, Player player) {
        if (slotId >= 0 && slotId < slots.size() && getSlot(slotId) instanceof LegacySlot slot
                && slot.isAm2SpellBook() && swapAm2SpellBook(slot, button, type, player)) return;
        if (!overridesSlotClick || inSlotClick || mustRunModern(preDragEra, type)) {
            super.clicked(slotId, button, type, player);
            return;
        }
        inSlotClick = true;
        try {
            legacy.slotClick(slotId, button, type.ordinal(), legacyPlayer(player));
        } finally {
            inSlotClick = false;
        }
    }

    /** The legacy version of the mod whose module (translated jar) holds the class (all mods share one class loader), else the shim package's. */
    private static org.kylepitcock.legacyconnector.api.LegacyVersion versionOf(Class<?> cls) {
        ClassLoader loader = cls.getClassLoader();
        for (var r : org.kylepitcock.legacyconnector.core.LegacyMods.all()) {
            if (r.mainClass == null || r.mainClass.getModule() != cls.getModule() || r.mainClass.getClassLoader() != loader) continue;
            String v = r.metadata != null && r.metadata.has("sourceVersion") ? r.metadata.get("sourceVersion").getAsString() : r.version;
            if ("1.2.5".equals(v)) return org.kylepitcock.legacyconnector.api.LegacyVersion.V1_2_5;
            if ("1.4.7".equals(v)) return org.kylepitcock.legacyconnector.api.LegacyVersion.V1_4_7;
            return null;
        }
        return org.kylepitcock.legacyconnector.api.internal.VersionLookup.of(cls).orElse(null);
    }

    private static final ClassValue<Boolean> PRE_1_5 = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return isPreDragEra(versionOf(type));
        }
    };

    /** Whether the class is one of a Minecraft 1.4.7 (or 1.2.5) mod. */
    public static boolean isPreDragEraClass(Class<?> cls) {
        return PRE_1_5.get(cls);
    }

    /** 1.4.7 and older containers have no click modes 4 (throw), 5 (drag split, arrived in 1.5) and 6 (collect). */
    static boolean isPreDragEra(org.kylepitcock.legacyconnector.api.LegacyVersion version) {
        return version == org.kylepitcock.legacyconnector.api.LegacyVersion.V1_4_7 || version == org.kylepitcock.legacyconnector.api.LegacyVersion.V1_2_5;
    }

    /**
     * Whether a click is run by the modern algorithm instead of the mod's slotClick: a pre-1.5 override (Railcraft's) reads the drag packets
     * (slot -999, the stage mask as the button) as plain clicks outside the window and drops the carried stack, so the drag is done by the
     * host, through the legacy slots' isItemValid / stack limits.
     */
    static boolean mustRunModern(boolean preDragEra, ClickType type) {
        return preDragEra && type.ordinal() >= 4;
    }

    private boolean swapAm2SpellBook(LegacySlot slot, int button, ClickType type, Player player) {
        boolean cursor = type == ClickType.PICKUP && (button == 0 || button == 1);
        boolean hotbar = type == ClickType.SWAP && (button >= 0 && button < 9 || button == 40);
        if (!cursor && !hotbar) return false;
        var replacement = cursor ? getCarried() : player.getInventory().getItem(button);
        var book = slot.getItem();
        if (replacement.isEmpty() || replacement.getCount() > slot.getMaxStackSize(replacement) || !slot.mayPlace(replacement)
                || cursor && net.minecraft.world.item.ItemStack.isSameItemSameComponents(book, replacement)) return false;

        // Finish the outgoing recipe before inserting an item that can replace the table's recipe.
        var taken = slot.safeTake(book.getCount(), Integer.MAX_VALUE, player);
        if (taken.isEmpty()) return false;
        slot.setByPlayer(replacement);
        if (cursor) setCarried(taken);
        else player.getInventory().setItem(button, taken);
        return true;
    }

    @Override
    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack stack, net.minecraft.world.inventory.Slot slot) {
        if (slot instanceof LegacySlot legacySlot && (legacySlot.isAm2SpellBook() || preDragEra && isPhantom(legacySlot.legacy())
                || !legacy.func_94530_a(ItemStack.mcc$wrap(stack), legacySlot.legacy()))) return false;
        return super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean canDragTo(net.minecraft.world.inventory.Slot slot) {
        if (!(slot instanceof LegacySlot legacySlot)) return super.canDragTo(slot);
        return !(preDragEra && isPhantom(legacySlot.legacy())) && legacy.canDragIntoSlot(legacySlot.legacy());
    }

    /**
     * A pre-1.5 ghost slot (a recipe or filter pattern, marked by an {@code isPhantom()} of the mod's slot class) was filled only by the
     * container's own click code: a drag would move real items into it and gathering would take its pattern out as real items.
     */
    private static boolean isPhantom(legacyconnector.v1_7_10.net.minecraft.inventory.Slot slot) {
        try {
            var method = slot.getClass().getMethod("isPhantom");
            return method.getReturnType() == boolean.class && (boolean) method.invoke(slot);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** The modern click algorithm, for {@code Container.slotClick} to fall back to. */
    public void mcc$modernClick(int slotId, int button, int mode, EntityPlayer legacyPlayer) {
        var types = ClickType.values();
        super.clicked(slotId, button, mode >= 0 && mode < types.length ? types[mode] : ClickType.PICKUP, player);
    }

    /** The mod adds the player to the container's listeners itself (it opened the container by hand); the menu must not add another. */
    public void mcc$crafterManaged() {
        crafterAdded = true;
    }

    /** Client: the screen was built from a mod's own packet and the server's window id has not arrived yet. */
    private boolean detached;

    public boolean mcc$detached() {
        return detached;
    }

    public void mcc$setDetached(boolean detached) {
        this.detached = detached;
    }

    private static final java.lang.reflect.Field CONTAINER_ID = containerIdField();

    private static java.lang.reflect.Field containerIdField() {
        try {
            var f = AbstractContainerMenu.class.getField("containerId");
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Gives a detached menu the window id the server opened its container under ({@code containerId} is final). */
    public boolean mcc$setWindowId(int id) {
        if (CONTAINER_ID == null) return false;
        try {
            CONTAINER_ID.setInt(this, id);
            legacy.windowId = id;
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    public Container legacy() {
        return legacy;
    }

    /**
     * The client's legacy container can have other slots than the server's (a tile entity that has not arrived yet when the GUI
     * was built): the server's content packet then names slots that do not exist here. Modern code throws and disconnects; the
     * slots that exist are filled and the rest ignored.
     */
    @Override
    public void initializeContents(int stateId, List<net.minecraft.world.item.ItemStack> items, net.minecraft.world.item.ItemStack carried) {
        for (int i = 0; i < items.size() && i < slots.size(); i++) getSlot(i).set(items.get(i));
        setCarried(carried);
    }

    @Override
    public void setItem(int slot, int stateId, net.minecraft.world.item.ItemStack stack) {
        if (slot >= 0 && slot < slots.size()) super.setItem(slot, stateId, stack);
    }

    public Object clientGui() {
        return clientGui;
    }

    private EntityPlayer legacyPlayer(Player p) {
        return (EntityPlayer) EntityBridge.wrap(p);
    }

    @Override
    public net.minecraft.world.item.ItemStack quickMoveStack(Player player, int index) {
        if (getSlot(index) instanceof LegacySlot slot && slot.isAm2SpellBook()) {
            // AM2's shift-transfer copies the unfinished book without invoking the pickup hook.
            var book = slot.getItem();
            for (int target = slots.size() - 1; target > 0; target--) {
                var destination = getSlot(target);
                if (destination.hasItem() || !destination.mayPlace(book) || book.getCount() > destination.getMaxStackSize(book)) continue;
                var taken = slot.safeTake(book.getCount(), Integer.MAX_VALUE, player);
                if (!taken.isEmpty()) destination.setByPlayer(taken);
                return taken;
            }
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
        ItemStack result = legacy.transferStackInSlot(legacyPlayer(player), index);
        return ItemStack.mcc$toModern(result);
    }

    @Override
    public boolean stillValid(Player player) {
        return legacy.canInteractWith(legacyPlayer(player));
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        legacy.onContainerClosed(legacyPlayer(player));
    }

    @Override
    public void broadcastChanges() {
        if (player instanceof ServerPlayer sp && !crafterAdded) {
            crafterAdded = true;
            ICrafting listener = org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge.wrap(sp) instanceof ICrafting c ? c : new Crafter(sp);
            // a container that registered the player itself (fake-player GUIs call addCraftingToCrafters) must not be added twice: "Listener already listening"
            if (!legacy.mcc$hasCrafter(listener)) legacy.addCraftingToCrafters(listener);
        }
        LegacySlot.syncing(super::broadcastChanges);
        // A container whose mod registers the player itself (IC2's launchGui: openContainer = c, then addCraftingToCrafters) is hosted
        // before that call: change detection with no listener cached the first values (a BatBox's energy) without sending them, and the
        // mod sends a value again only when it changes, so the client showed 0 for a full, idle machine.
        if (legacy.mcc$hasCrafters()) legacy.detectAndSendChanges();
    }

    @Override
    public void broadcastFullState() {
        LegacySlot.syncing(super::broadcastFullState);
    }

    @Override
    public void sendAllDataToRemote() {
        LegacySlot.syncing(super::sendAllDataToRemote);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        return legacy.enchantItem(legacyPlayer(player), id);
    }

    /** Server-side listener: slot syncing is modern; progress bars travel through our own payload. */
    private record Crafter(ServerPlayer player) implements ICrafting {
        @Override
        public void sendContainerAndContentsToPlayer(Container container, List items) {
        }

        @Override
        public void sendSlotContents(Container container, int slot, ItemStack stack) {
        }

        @Override
        public void sendProgressBarUpdate(Container container, int id, int value) {
            GuiBridge.sendProgressBar(player, container.windowId, id, value);
        }
    }
}
