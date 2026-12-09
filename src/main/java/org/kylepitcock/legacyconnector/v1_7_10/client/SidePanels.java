package org.kylepitcock.legacyconnector.v1_7_10.client;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/**
 * What a legacy container screen draws beside its own window: side tabs and ledgers that open over the item list. Mods that told NEI
 * about them have an NEI GUI handler; the older ones (1.4.7 Thermal Expansion's tabs) told nobody, so the textured rectangles of a frame
 * that reach past the window's left or right edge are remembered, and JEI keeps its list out of them.
 */
public final class SidePanels {
    /** The screen being drawn (render thread only). */
    private static SidePanels current;

    private int left;
    private int right;
    private int screenWidth;
    /** {x0, y0, x1, y1} of what reaches out on each side in the frame being drawn, or null. */
    private int[] leftBox;
    private int[] rightBox;
    private List<int[]> areas = List.of();

    public void begin(int guiLeft, int guiWidth, int screenWidth) {
        this.left = guiLeft;
        this.right = guiLeft + guiWidth;
        this.screenWidth = screenWidth;
        leftBox = null;
        rightBox = null;
        current = this;
    }

    public void end() {
        if (current == this) current = null;
        List<int[]> out = new ArrayList<>(2);
        if (leftBox != null) out.add(rect(leftBox));
        if (rightBox != null) out.add(rect(rightBox));
        areas = out;
    }

    private static int[] rect(int[] box) {
        return new int[] {box[0], box[1], box[2] - box[0], box[3] - box[1]};
    }

    /** The areas of the last frame, as {x, y, width, height} in screen coordinates. */
    public List<int[]> areas() {
        return areas;
    }

    /** A textured rectangle the legacy GUI drew, in the coordinates of {@code pose}. */
    public static void drawn(com.mojang.blaze3d.vertex.PoseStack pose, int x, int y, int width, int height) {
        SidePanels panels = current;
        if (panels == null || width <= 0 || height <= 0) return;
        var matrix = pose.last().pose();
        Vector3f a = matrix.transformPosition(new Vector3f(x, y, 0));
        Vector3f b = matrix.transformPosition(new Vector3f(x + width, y + height, 0));
        panels.add(Math.round(Math.min(a.x, b.x)), Math.round(Math.min(a.y, b.y)), Math.round(Math.max(a.x, b.x)), Math.round(Math.max(a.y, b.y)));
    }

    /** A rectangle in screen coordinates. One wider than half the screen is a backdrop, not a panel. */
    void add(int x0, int y0, int x1, int y1) {
        if (x1 - x0 > screenWidth / 2) return;
        if (x1 > right + 2) rightBox = union(rightBox, Math.max(x0, right), y0, x1, y1);
        if (x0 < left - 2) leftBox = union(leftBox, x0, y0, Math.min(x1, left), y1);
    }

    private static int[] union(int[] box, int x0, int y0, int x1, int y1) {
        if (box == null) return new int[] {x0, y0, x1, y1};
        return new int[] {Math.min(box[0], x0), Math.min(box[1], y0), Math.max(box[2], x1), Math.max(box[3], y1)};
    }
}
