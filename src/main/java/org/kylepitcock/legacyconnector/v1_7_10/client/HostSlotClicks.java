package org.kylepitcock.legacyconnector.v1_7_10.client;

/**
 * The slot click of the mouse event a legacy GUI is being given. The hosting screen performs that click itself, with the drag-split and
 * double-click gathering that go with it; a GUI that carries its own copy of the old {@code GuiContainer.mouseClicked} (Forestry's) sent it a
 * second time, which placed or picked up the stack before the host could start a drag or count a double click.
 */
public final class HostSlotClicks {
    private static final int NONE = Integer.MIN_VALUE;
    private static int window;
    private static int slot = NONE;

    private HostSlotClicks() {}

    /** Runs {@code dispatch} (the legacy GUI's mouse handler) while the host owns the click on {@code slotId} of the window. */
    static void during(int windowId, int slotId, Runnable dispatch) {
        int previousWindow = window;
        int previousSlot = slot;
        window = windowId;
        slot = slotId;
        try {
            dispatch.run();
        } finally {
            window = previousWindow;
            slot = previousSlot;
        }
    }

    /** A slot click a legacy GUI sent that the hosting screen holds back until the mouse button is released. */
    record Held(int slot, int button) {}

    private static boolean holding;
    private static int holdingWindow;
    private static Held held;

    /**
     * Runs {@code dispatch} and keeps back the first left or right pickup click it sends on a slot of the window: null when it sent none.
     * For GUIs with their own copy of a pre-1.5 {@code GuiContainer}, which clicked on the press and knew no drag split.
     */
    static Held holdPickup(int windowId, Runnable dispatch) {
        holding = true;
        holdingWindow = windowId;
        held = null;
        try {
            dispatch.run();
            return held;
        } finally {
            holding = false;
            held = null;
        }
    }

    /** Whether the window click the legacy code sends now is one {@link #holdPickup} keeps back. */
    public static boolean heldByHost(int windowId, int slotId, int button, int mode) {
        if (!holding || held != null || windowId != holdingWindow || slotId < 0 || mode != 0 || button != 0 && button != 1) return false;
        held = new Held(slotId, button);
        return true;
    }

    static int none() {
        return NONE;
    }

    /** Whether a window click the legacy code sends now is the host's own: pickup, shift-click or clone of the slot under the mouse. */
    public static boolean ownedByHost(int windowId, int slotId, int mode) {
        return slot != NONE && windowId == window && slotId == slot && (mode == 0 || mode == 1 || mode == 3);
    }
}
