package legacyconnector.v1_12_2.net.minecraft.launchwrapper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

class LaunchClassLoaderTest {
    @Test void exposesLegacyForgeConstantsToRuntimeClassLookups() throws Exception {
        try (var loader = new LaunchClassLoader(getClass().getClassLoader())) {
            Class<?> constants = loader.findClass("net.minecraftforge.common.util.Constants");
            Class<?> nbt = loader.findClass("net.minecraftforge.common.util.Constants$NBT");
            assertEquals("legacyconnector.v1_12_2.net.minecraftforge.common.util.Constants", constants.getName());
            assertEquals(10, nbt.getField("TAG_COMPOUND").getInt(null));
            assertEquals(12, nbt.getField("TAG_LONG_ARRAY").getInt(null));
            assertEquals(99, nbt.getField("TAG_ANY_NUMERIC").getInt(null));
            assertEquals(3, loader.findClass("net.minecraftforge.common.util.Constants$BlockFlags")
                    .getField("DEFAULT").getInt(null));
            // GroovyScript's AsmDecompileHelper looks up the original source name as bytes.
            byte[] outer = loader.getClassBytes("net.minecraftforge.common.util.Constants");
            byte[] nested = loader.getClassBytes("net.minecraftforge.common.util.Constants$NBT");
            assertNotNull(outer);
            assertNotNull(nested);
            assertEquals("legacyconnector/v1_12_2/net/minecraftforge/common/util/Constants", new ClassReader(outer).getClassName());
            assertEquals("legacyconnector/v1_12_2/net/minecraftforge/common/util/Constants$NBT", new ClassReader(nested).getClassName());
        }
    }

    @Test void readsGameResourcesWithoutTreatingJdkClassesAsModBytes() throws Exception {
        try (var loader = new LaunchClassLoader(getClass().getClassLoader())) {
            assertNull(loader.getClassBytes("java.lang.Object"));
            assertNotNull(loader.getClassBytes(getClass().getName()));
            assertNull(loader.getClassBytes("net.minecraft.world.World"));
        }
    }

    @Test @SuppressWarnings("unchecked")
    void generatedClassesPublishedThroughLaunchWrappersCacheCanBeLoaded() throws Exception {
        try (var loader = new LaunchClassLoader(getClass().getClassLoader())) {
            ClassWriter writer = new ClassWriter(0);
            writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "probe/Generated", null, "java/lang/Object", null);
            writer.visitEnd();
            byte[] bytes = writer.toByteArray();
            var field = LaunchClassLoader.class.getDeclaredField("resourceCache");
            field.setAccessible(true);
            ((Map<String, byte[]>) field.get(loader)).put("probe.Generated", bytes);
            assertArrayEquals(bytes, loader.getClassBytes("probe.Generated"));
            Class<?> generated = loader.loadClass("probe.Generated");
            assertSame(loader, generated.getClassLoader());
            assertSame(generated, loader.findClass("probe.Generated"));
        }
    }
}
