package org.kylepitcock.legacyconnector.core.input;

/** Conversion between LWJGL 2 mouse binding codes and GLFW's button indexes. */
public final class MouseButtons {
    private static final int LAST_BUTTON = 7;
    private MouseButtons() {}

    public static boolean valid(int button) { return button >= 0 && button <= LAST_BUTTON; }

    /** A 1.12 key binding stores mouse button N as N - 100; -1 means no supported button. */
    public static int fromLegacyBinding(int code) {
        if (code < -100 || code > -100 + LAST_BUTTON) return -1;
        return code + 100;
    }
}
