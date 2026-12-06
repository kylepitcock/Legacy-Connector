package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;

class VanillaClassStubsTest {
    @Test
    void tileEntityStubKeepsNameAndSuperclass() {
        var stubs = VanillaClassStubs.forVersion("1.12.2");
        byte[] bytes = stubs.apply("net.minecraft.tileentity.TileEntity");
        assertNotNull(bytes);
        ClassReader r = new ClassReader(bytes);
        assertEquals("net/minecraft/tileentity/TileEntity", r.getClassName());
        assertEquals("java/lang/Object", r.getSuperName());
        assertNull(stubs.apply("com.example.Unknown"));
    }
}
