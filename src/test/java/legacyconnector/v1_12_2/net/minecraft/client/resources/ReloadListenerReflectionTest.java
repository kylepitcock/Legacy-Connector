package legacyconnector.v1_12_2.net.minecraft.client.resources;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReloadListenerReflectionTest {
    @Test
    void reflectedLegacyListControlsRealReloadDispatch() throws Exception {
        var manager = new SimpleReloadableResourceManager();
        var count = new AtomicInteger();
        IResourceManagerReloadListener listener = ignored -> count.incrementAndGet();
        var field = ReflectionHelper.findField(SimpleReloadableResourceManager.class, "reloadListeners", "field_110546_b");
        assertEquals(SimpleReloadableResourceManager.class, field.getDeclaringClass());
        @SuppressWarnings("unchecked") var listeners = (List<IResourceManagerReloadListener>) field.get(manager);
        listeners.add(listener);
        assertSame(listener, listeners.get(0));
        assertTrue(listeners.remove(listener));
        assertDoesNotThrow(manager::mcc$reloading);
        assertEquals(0, count.get());
    }
}
