package org.kylepitcock.legacyconnector.core.input;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class MouseButtonsTest {
    @Test void distinguishesLegacyBindingCodesFromRawMouseIndexes() {
        assertFalse(MouseButtons.valid(-100));
        assertFalse(MouseButtons.valid(-1));
        assertFalse(MouseButtons.valid(8));
        assertTrue(MouseButtons.valid(0));
        assertTrue(MouseButtons.valid(7));
        assertEquals(0, MouseButtons.fromLegacyBinding(-100));
        assertEquals(7, MouseButtons.fromLegacyBinding(-93));
        assertEquals(-1, MouseButtons.fromLegacyBinding(-101));
        assertEquals(-1, MouseButtons.fromLegacyBinding(-92));
        assertEquals(-1, MouseButtons.fromLegacyBinding(0));
    }

    @Test void invalidRawButtonsReturnWithoutAWindowOrGlfwCall() {
        assertFalse(legacyconnector.v1_7_10.org.lwjgl.input.Mouse.isButtonDown(-100));
        assertFalse(legacyconnector.v1_12_2.org.lwjgl.input.Mouse.isButtonDown(-1));
        assertFalse(legacyconnector.v1_12_2.org.lwjgl.input.Mouse.isButtonDown(8));
        assertEquals(7, legacyconnector.v1_12_2.org.lwjgl.input.Mouse.getButtonIndex("BUTTON7"));
        assertEquals(8, legacyconnector.v1_12_2.org.lwjgl.input.Mouse.getButtonIndex("BUTTON8"));
        assertEquals(15, legacyconnector.v1_12_2.org.lwjgl.input.Mouse.getButtonIndex("BUTTON15"));
        assertEquals(-1, legacyconnector.v1_12_2.org.lwjgl.input.Mouse.getButtonIndex("BUTTON16"));
        assertEquals(-1, legacyconnector.v1_12_2.org.lwjgl.input.Mouse.getButtonIndex("BUTTON00"));
        assertEquals(-1, legacyconnector.v1_12_2.org.lwjgl.input.Mouse.getButtonIndex("BUTTON+1"));
        assertEquals(-1, legacyconnector.v1_12_2.org.lwjgl.input.Mouse.getButtonIndex("button1"));
    }
}
