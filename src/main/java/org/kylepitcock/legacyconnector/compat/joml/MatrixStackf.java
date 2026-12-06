package org.kylepitcock.legacyconnector.compat.joml;

/** Compatibility for JOML's renamed float matrix stack used by legacy mods. */
public class MatrixStackf extends org.joml.Matrix4fStack {
    public MatrixStackf() { super(); }
    public MatrixStackf(int stackSize) { super(stackSize); }

    @Override public MatrixStackf clear() { super.clear(); return this; }
    @Override public MatrixStackf pushMatrix() { super.pushMatrix(); return this; }
    @Override public MatrixStackf popMatrix() { super.popMatrix(); return this; }
}
