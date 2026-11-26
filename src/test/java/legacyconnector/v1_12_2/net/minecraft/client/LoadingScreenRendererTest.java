package legacyconnector.v1_12_2.net.minecraft.client;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Modifier;
import legacyconnector.v1_12_2.net.minecraft.client.shader.Framebuffer;
import legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.junit.jupiter.api.Test;

class LoadingScreenRendererTest {
    @Test
    void forgeLookupFindsTheActualInstanceFramebuffer() {
        var field = ReflectionHelper.findField(LoadingScreenRenderer.class, "field_146588_g", "framebuffer");
        assertEquals(LoadingScreenRenderer.class, field.getDeclaringClass());
        assertEquals(Framebuffer.class, field.getType());
        assertFalse(Modifier.isStatic(field.getModifiers()));
    }
}
