package legacyconnector.v1_12_2.org.lwjgl.input;

/** LWJGL 2 mouse polling for 1.12.2 mods: the 1.7.10 shim's implementation on the modern window. */
public class Mouse extends legacyconnector.v1_7_10.org.lwjgl.input.Mouse {
    private static Cursor nativeCursor;

    /** LWJGL 2's wheel delta for the current event. Legacy code may reflectively change it. */
    private static volatile int event_dwheel;

    public static int mcc$getEventWheel() {
        return event_dwheel;
    }

    public static void mcc$setEventWheel(int wheel) {
        event_dwheel = wheel;
    }


    /** The modern window keeps its own cursor: the legacy one is only remembered, so getNativeCursor answers consistently. */
    public static Cursor setNativeCursor(Cursor cursor) {
        Cursor old = nativeCursor;
        nativeCursor = cursor;
        return old;
    }

    public static Cursor getNativeCursor() {
        return nativeCursor;
    }

    public static void setClipMouseCoordinatesToWindow(boolean clip) {
    }

    /** LWJGL 2 names BUTTON0 through BUTTON15, independent of the current device. */
    public static int getButtonIndex(String buttonName) {
        if (buttonName == null || !buttonName.startsWith("BUTTON")) return -1;
        try {
            int i = Integer.parseInt(buttonName.substring(6));
            return i >= 0 && i < 16 && buttonName.equals("BUTTON" + i) ? i : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** LWJGL 2 sampled the device into its event queue here; the modern window delivers its input by callbacks. */
    public static void poll() {
    }

    /** The cursor is the modern window's. */
    public static void updateCursor() {
    }

    // The event being handled: while a 1.12.2 mouse event is dispatched (a legacy screen's handleMouseInput, Forge's GuiScreenEvent.MouseInputEvent
    // and InputEvent.MouseInputEvent) its LWJGL 2 state is in InputEvent1122; otherwise the 1.7.10 shim's (the event being played).

    public static int getEventButton() {
        return org.kylepitcock.legacyconnector.v1_12_2.client.InputEvent1122.mouseDispatching
                ? org.kylepitcock.legacyconnector.v1_12_2.client.InputEvent1122.eventButton : legacyconnector.v1_7_10.org.lwjgl.input.Mouse.getEventButton();
    }

    public static boolean getEventButtonState() {
        return org.kylepitcock.legacyconnector.v1_12_2.client.InputEvent1122.mouseDispatching
                ? org.kylepitcock.legacyconnector.v1_12_2.client.InputEvent1122.eventButtonState : legacyconnector.v1_7_10.org.lwjgl.input.Mouse.getEventButtonState();
    }

    public static int getEventX() {
        return org.kylepitcock.legacyconnector.v1_12_2.client.InputEvent1122.mouseDispatching
                ? org.kylepitcock.legacyconnector.v1_12_2.client.InputEvent1122.eventX : legacyconnector.v1_7_10.org.lwjgl.input.Mouse.getEventX();
    }

    public static int getEventY() {
        return org.kylepitcock.legacyconnector.v1_12_2.client.InputEvent1122.mouseDispatching
                ? org.kylepitcock.legacyconnector.v1_12_2.client.InputEvent1122.eventY : legacyconnector.v1_7_10.org.lwjgl.input.Mouse.getEventY();
    }

    public static int getEventDWheel() {
        return org.kylepitcock.legacyconnector.v1_12_2.client.InputEvent1122.mouseDispatching
                ? event_dwheel : legacyconnector.v1_7_10.org.lwjgl.input.Mouse.getEventDWheel();
    }
}
