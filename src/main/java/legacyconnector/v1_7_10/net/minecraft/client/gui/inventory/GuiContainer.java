package legacyconnector.v1_7_10.net.minecraft.client.gui.inventory;

import legacyconnector.v1_7_10.net.minecraft.client.gui.GuiScreen;
import legacyconnector.v1_7_10.net.minecraft.inventory.Container;
import legacyconnector.v1_7_10.net.minecraft.inventory.Slot;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/**
 * 1.7.10 container screen. Slot rendering, item dragging and clicking are performed by the hosting modern
 * {@code AbstractContainerScreen}; the legacy class contributes its background, foreground and buttons.
 */
public abstract class GuiContainer extends GuiScreen {
    protected static final ResourceLocation inventoryBackground = new ResourceLocation("textures/gui/container/inventory.png");
    protected int xSize = 176;
    protected int ySize = 166;
    public Container inventorySlots;
    protected int guiLeft;
    protected int guiTop;

    public GuiContainer(Container container) {
        this.inventorySlots = container;
        this.allowUserInput = true;
    }

    @Override
    public void initGui() {
        super.initGui();
        this.guiLeft = (this.width - this.xSize) / 2;
        this.guiTop = (this.height - this.ySize) / 2;
    }

    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
    }

    protected abstract void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY);

    /** The slots an item stack is being spread over while dragging (the hosting screen's quick-craft slots, kept in sync). */
    protected final java.util.Set dragSplittingSlots = new java.util.HashSet();
    protected boolean dragSplitting;

    @SuppressWarnings("unchecked")
    public void mcc$setDragSplitting(boolean active, Iterable<Slot> slots) {
        dragSplitting = active;
        dragSplittingSlots.clear();
        if (active) for (Slot s : slots) dragSplittingSlots.add(s);
    }

    protected boolean isMouseOverSlot(Slot slot, int mouseX, int mouseY) {
        return isPointInRegion(slot.xDisplayPosition, slot.yDisplayPosition, 16, 16, mouseX, mouseY);
    }

    protected boolean isPointInRegion(int x, int y, int w, int h, int mouseX, int mouseY) {
        mouseX -= guiLeft;
        mouseY -= guiTop;
        return mouseX >= x - 1 && mouseX < x + w + 1 && mouseY >= y - 1 && mouseY < y + h + 1;
    }

    /** NEI 1.4.7 / 1.5.2 patched {@code GuiContainer} with a {@code manager} field (see {@link #mcc$get$manager}). */
    public legacyconnector.v1_7_10.codechicken.nei.forge.GuiContainerManager manager;
    /** The manager a stand-in screen was given (the recipe screen of the JEI bridge); other screens get theirs from the manager table. */
    public legacyconnector.v1_7_10.codechicken.nei.forge.GuiContainerManager mcc$manager;

    /** The virtual {@code GuiContainer.manager} of NEI 1.4.7 / 1.5.2: the screen's drawing hub. */
    public static legacyconnector.v1_7_10.codechicken.nei.forge.GuiContainerManager mcc$get$manager(GuiContainer self) {
        if (self != null && self.mcc$manager != null) return self.mcc$manager;
        return legacyconnector.v1_7_10.codechicken.nei.forge.GuiContainerManager.getManager(self);
    }

    /** The slot under GUI coordinates (x, y), or null. */
    public Slot mcc$slotAt(int x, int y) {
        return inventorySlots == null ? null : getSlotAtPosition(x, y);
    }

    protected Slot getSlotAtPosition(int x, int y) {
        for (Object o : inventorySlots.inventorySlots) {
            Slot s = (Slot) o;
            if (isPointInRegion(s.xDisplayPosition, s.yDisplayPosition, 16, 16, x, y)) return s;
        }
        return null;
    }

    /** The slot under the pointer, as the hosting modern screen tracks it (1.7.10's private {@code theSlot}). */
    public java.util.function.Supplier<legacyconnector.v1_7_10.net.minecraft.inventory.Slot> mcc$hovered;

    private legacyconnector.v1_7_10.net.minecraft.inventory.Slot mcc$theSlot() {
        return mcc$hovered == null ? null : mcc$hovered.get();
    }

    /**
     * A number key over a slot swaps that slot with the hotbar slot of the key (click mode 2), while the cursor holds nothing; true when it did
     * (1.7.10's {@code checkHotbarKeys}). The hosting screen hands every key to a GUI that overrides {@code keyTyped}, so the swap the modern
     * screen would do itself is done here, where the GUI's own {@code super.keyTyped} call reaches it.
     */
    protected boolean checkHotbarKeys(int key) {
        var player = org.kylepitcock.legacyconnector.v1_7_10.client.ClientPlayers.local();
        var slot = mcc$theSlot();
        if (player == null || slot == null || !player.containerMenu.getCarried().isEmpty()) return false;
        var settings = legacyconnector.v1_7_10.net.minecraft.client.Minecraft.mcc$get$gameSettings(mc);
        if (settings == null) return false;
        for (int j = 0; j < 9; j++) {
            if (key == settings.keyBindsHotbar[j].getKeyCode()) {
                handleMouseClick(slot, slot.slotNumber, j, 2);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    // Bridge accessors for the hosting modern screen.
    public int mcc$xSize() {
        return xSize;
    }

    public int mcc$ySize() {
        return ySize;
    }

    public void mcc$setOrigin(int left, int top) {
        this.guiLeft = left;
        this.guiTop = top;
    }

    public void mcc$drawBackground(float partialTicks, int mouseX, int mouseY) {
        drawGuiContainerBackgroundLayer(partialTicks, mouseX, mouseY);
    }

    public void mcc$drawForeground(int mouseX, int mouseY) {
        drawGuiContainerForegroundLayer(mouseX, mouseY);
    }

    /** Clicks a slot as the player would; {@code mode}: 0 pickup, 1 quick move, 2 swap, 3 clone, 4 throw, 5 quick craft, 6 pickup all (the server runs the container's slotClick). */
    protected void handleMouseClick(legacyconnector.v1_7_10.net.minecraft.inventory.Slot slot, int slotId, int button, int mode) {
        if (slot != null) slotId = slot.slotNumber;
        var mcm = net.minecraft.client.Minecraft.getInstance();
        if (mcm.gameMode == null || mcm.player == null || inventorySlots == null) return;
        if (org.kylepitcock.legacyconnector.v1_7_10.client.HostSlotClicks.ownedByHost(inventorySlots.windowId, slotId, mode)) return;
        var types = net.minecraft.world.inventory.ClickType.values();
        mcm.gameMode.handleInventoryMouseClick(inventorySlots.windowId, slotId, button, types[Math.max(0, Math.min(mode, types.length - 1))], org.kylepitcock.legacyconnector.v1_7_10.client.ClientPlayers.local());
    }

    /** The hosting screen's entry to a GUI's own {@link #handleMouseClick} override (Applied Energistics' terminals send their own packet for a click on a network slot). */
    public final void mcc$handleMouseClick(legacyconnector.v1_7_10.net.minecraft.inventory.Slot slot, int slotId, int button, int mode) {
        handleMouseClick(slot, slotId, button, mode);
    }

    /** NEI's public entry to {@link #handleMouseClick} (it clicks slots for its recipe overlay and item delete). */
    public void sendMouseClick(legacyconnector.v1_7_10.net.minecraft.inventory.Slot slot, int slotId, int button, int mode) {
        handleMouseClick(slot, slotId, button, mode);
    }

    /** 1.4.7 to 1.6.4's name of the slot drawing. */
    protected void drawSlotInventory(legacyconnector.v1_7_10.net.minecraft.inventory.Slot slot) {
        func_146977_a(slot);
    }

    /** 1.7.10's (SRG) name of the slot drawing. */
    protected void func_146977_a(legacyconnector.v1_7_10.net.minecraft.inventory.Slot slot) {
        mcc$drawSlotBase(slot);
    }

    /**
     * Not a legacy name of the slot drawing (1.7.10 has only {@code func_146977_a}): kept for callers, but the layer never calls it, because mods
     * declare their own unrelated {@code drawSlot(Slot)} (Xycraft's GuiGeneric draws a slot's background frame with it; called as the slot
     * drawing, every item and fluid of its GUIs vanished).
     */
    protected void drawSlot(legacyconnector.v1_7_10.net.minecraft.inventory.Slot slot) {
        mcc$drawSlotBase(slot);
    }

    /**
     * 1.7.10's slot drawing: the stack through the static {@code itemRender} (item, then its overlay). The hosting screen only calls the
     * legacy slot drawing for a GUI that overrides it (Applied Energistics swaps {@code itemRender} for its own renderer there, whose
     * overlay writes "Craft" on the craftable entries of a terminal, and tints invalid slots). A stack the modern slot drawing can show
     * as is goes back to the host ({@link #mcc$modernSlotDrawer}), which also draws empty slots' background icons and drag previews.
     */
    private void mcc$drawSlotBase(legacyconnector.v1_7_10.net.minecraft.inventory.Slot slot) {
        if (slot == null) return;
        legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack = slot.getStack();
        boolean ownRenderer = itemRender != null && itemRender.getClass() != legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderItem.class;
        boolean modernCanShow = stack == null || !stack.mcc$modern().isEmpty();
        if (mcc$modernSlotDrawer != null && modernCanShow && !ownRenderer) {
            mcc$modernSlotDrawer.accept(slot);
            return;
        }
        if (stack == null || itemRender == null) return;
        var textures = mc == null ? null : mc.getTextureManager();
        float z = itemRender.zLevel;
        itemRender.zLevel = 100.0F;
        try {
            itemRender.renderItemAndEffectIntoGUI(fontRendererObj, textures, stack, slot.xDisplayPosition, slot.yDisplayPosition);
            itemRender.renderItemOverlayIntoGUI(fontRendererObj, textures, stack, slot.xDisplayPosition, slot.yDisplayPosition);
        } finally {
            itemRender.zLevel = z;
        }
    }

    /** Set by the hosting screen: draws a legacy slot the modern way (the matching modern slot's own rendering). */
    public java.util.function.Consumer<legacyconnector.v1_7_10.net.minecraft.inventory.Slot> mcc$modernSlotDrawer;

    /** The hosting screen's entry to the legacy slot drawing (a GUI's {@code drawSlotInventory} / {@code func_146977_a} override). */
    public final void mcc$drawSlot(legacyconnector.v1_7_10.net.minecraft.inventory.Slot slot) {
        drawSlotInventory(slot);
    }

    // Members125 batch 3: the accessors NEI's patched GuiContainer of 1.2.5 added

    /** The game instance ({@code mc} of the screen, which NEI's patch exposed as a method). */
    public legacyconnector.v1_7_10.net.minecraft.client.Minecraft mcc125$mc() {
        return legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft();
    }

    public legacyconnector.v1_7_10.net.minecraft.client.Minecraft mc() {
        return mcc125$mc();
    }

    public legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer fontRenderer() {
        return fontRendererObj;
    }

    public void setZLevel(int level) {
        this.zLevel = level;
    }

    /** NEI's {@code clickSlot(slot, slotId, button, shift)}: a click on a slot, shift as click mode 1. */
    public void clickSlot(legacyconnector.v1_7_10.net.minecraft.inventory.Slot slot, int slotId, int button, boolean shift) {
        handleMouseClick(slot, slotId, button, shift ? 1 : 0);
    }

    /**
     * 1.7.10's GuiContainer closed on Escape and on the inventory key, so a screen that handles keys itself (a focused text
     * field of its own) keeps the keystroke by not calling super. The hosting modern screen leaves the inventory key to this method
     * when the legacy GUI overrides keyTyped (a name field would otherwise close the GUI on every "e").
     */
    @Override
    protected void keyTyped(char c, int keyCode) {
        if (keyCode == 0) return;
        boolean inventoryKey = false;
        try {
            var settings = legacyconnector.v1_7_10.net.minecraft.client.Minecraft.mcc$get$gameSettings(mc);
            inventoryKey = settings != null && settings.keyBindInventory.getKeyCode() == keyCode;
        } catch (RuntimeException | LinkageError ignored) {
            // no settings yet
        }
        if (keyCode == 1 || inventoryKey) {
            var player = org.kylepitcock.legacyconnector.v1_7_10.client.ClientPlayers.local();
            if (player != null) player.closeContainer();
            else super.keyTyped(c, keyCode);
            return;
        }
        // as 1.7.10's GuiContainer.keyTyped after the close checks: hotbar swap, pick block and drop over a slot holding a stack
        checkHotbarKeys(keyCode);
        var slot = mcc$theSlot();
        if (slot != null && slot.getHasStack()) {
            try {
                var settings = legacyconnector.v1_7_10.net.minecraft.client.Minecraft.mcc$get$gameSettings(mc);
                if (settings != null && keyCode == settings.keyBindPickBlock.getKeyCode()) {
                    handleMouseClick(slot, slot.slotNumber, 0, 3);
                } else if (settings != null && keyCode == settings.keyBindDrop.getKeyCode()) {
                    handleMouseClick(slot, slot.slotNumber, isCtrlKeyDown() ? 1 : 0, 4);
                }
            } catch (RuntimeException | LinkageError ignored) {
                // no settings yet
            }
        }
    }

    /**
     * NEI's patched GuiContainer (1.4.7, 1.5.2) added this: a screen overrides it to name what lies under the pointer, and NEI drew the
     * lines as the tooltip. The hosting screen does that (Xycraft's tank and Fabricator tell a tank's content only here, #327).
     */
    public java.util.List handleTooltip(int mouseX, int mouseY, java.util.List currentTip) {
        return currentTip;
    }

    /** NEI's other addition: a screen's changes to the tooltip of the stack under the pointer ({@code stack} null over none). */
    public java.util.List handleItemTooltip(legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack, int mouseX, int mouseY, java.util.List currentTip) {
        return currentTip;
    }

    /** NEI's {@code containerKeyPress(char, key)}: hands a key to the container screen. */
    public void containerKeyPress(char typed, int key) {
        keyTyped(typed, key);
    }
}
