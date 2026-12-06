package legacyconnector.v1_12_2.net.minecraft.client.renderer;

import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GlStateManagerAccessTest {
    @Test
    void integerCullFaceIsPublicStaticForLegacyAccessTransformers() throws Exception {
        var method = GlStateManager.class.getMethod("cullFace", int.class);
        assertTrue(Modifier.isPublic(method.getModifiers()));
        assertTrue(Modifier.isStatic(method.getModifiers()));
        assertEquals(void.class, method.getReturnType());
    }
}
