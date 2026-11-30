package legacyconnector.v1_12_2.net.minecraftforge.common.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigManager1122Test {
    private static final String MOD_ID = "legacyconnector_configmanager_test";

    @TempDir
    Path configDir;

    @Test
    void emptyCategoryListsFinalHolderCategoriesAndSyncsNestedValues() {
        ConfigManager.mcc$configDir(configDir.toFile());
        try {
            ConfigManager.mcc$register(OverLastStyleConfig.class);
            ConfigManager.sync(MOD_ID, Config.Type.INSTANCE);

            Set<String> categories = ConfigManager.mcc$categories(MOD_ID).stream()
                    .map(ConfigCategory::getName)
                    .collect(Collectors.toSet());
            assertEquals(Set.of("client", "mechanics"), categories);

            Configuration config = ConfigManager.getConfiguration(MOD_ID, "config-manager-test");
            assertTrue(config.hasCategory("client.display"));
            assertTrue(config.hasKey("client.display", "barPosition"));
            assertTrue(config.hasKey("mechanics", "showDirtyClock"));
            assertEquals("top left", config.get("client.display", "barPosition", "").getString());
        } finally {
            ConfigManager.mcc$configDir(new File("config"));
        }
    }

    @Config(modid = MOD_ID, name = "config-manager-test", category = "")
    private static final class OverLastStyleConfig {
        @Config.Name("client")
        public static final Client CLIENT = new Client();

        @Config.Name("mechanics")
        public static final Mechanics MECHANICS = new Mechanics();
    }

    private static final class Client {
        public final Display DISPLAY = new Display();
    }

    private static final class Display {
        public String barPosition = "top left";
    }

    private static final class Mechanics {
        public boolean showDirtyClock = false;
    }
}
