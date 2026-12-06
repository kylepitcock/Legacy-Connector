package legacyconnector.v1_12_2.net.minecraftforge.fml.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;
import java.nio.file.Path;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.ASMDataTable;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.event.FMLConstructionEvent;
import net.neoforged.fml.loading.FMLPaths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConstructionLifecycleTest {
    @TempDir Path gameDir;

    public static final class Listener {
        int calls;
        FMLConstructionEvent event;
        @Subscribe public void construction(FMLConstructionEvent event) { calls++; this.event = event; }
    }

    @Test
    void preservesNoArgumentConstructorForExistingBytecode() throws Exception {
        assertNotNull(FMLConstructionEvent.class.getConstructor().newInstance());
    }

    @Test
    void constructionIsDeliveredOnceWithForgePayload() throws Exception {
        FMLPaths.loadAbsolutePaths(gameDir);
        var controllerField = Loader.class.getDeclaredField("modController");
        controllerField.setAccessible(true);
        var controller = (LoadController) controllerField.get(Loader.instance());
        var busField = LoadController.class.getDeclaredField("masterChannel");
        busField.setAccessible(true);
        EventBus bus = (EventBus) busField.get(controller);
        Listener listener = new Listener();
        var loader = new ModClassLoader(getClass().getClassLoader());
        var table = new ASMDataTable();
        var reverse = ArrayListMultimap.<String, String>create();
        reverse.put("dependency", "consumer");
        bus.register(listener);
        Loader.mcc$setState(LoaderState.LOADING);
        try {
            Loader.mcc$distributeState(LoaderState.CONSTRUCTING, loader, table, reverse);
            Loader.mcc$distributeState(LoaderState.CONSTRUCTING, loader, table, reverse);
            assertEquals(1, listener.calls);
            assertSame(loader, listener.event.getModClassLoader());
            assertSame(table, listener.event.getASMHarvestedData());
            assertSame(reverse, listener.event.getReverseDependencies());
        } finally {
            bus.unregister(listener);
            Loader.mcc$setState(LoaderState.LOADING);
        }
    }
}
