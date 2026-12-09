package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SidePanelsTest {
    @Test
    void tabsBesideTheWindowAreKept() {
        SidePanels panels = new SidePanels();
        panels.begin(100, 176, 480);
        panels.add(100, 20, 276, 186); // the window itself
        panels.add(276, 30, 380, 60);
        panels.add(272, 60, 300, 90); // overlapping the edge
        panels.add(78, 30, 100, 52);
        panels.add(0, 0, 480, 270); // a backdrop
        panels.end();
        assertEquals(2, panels.areas().size());
        assertArrayEquals(new int[] {78, 30, 22, 22}, panels.areas().get(0));
        assertArrayEquals(new int[] {276, 30, 104, 60}, panels.areas().get(1));
    }
}
