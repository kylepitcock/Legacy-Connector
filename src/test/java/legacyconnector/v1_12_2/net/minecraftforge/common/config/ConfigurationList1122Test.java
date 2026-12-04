package legacyconnector.v1_12_2.net.minecraftforge.common.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationList1122Test {
    @TempDir
    Path directory;

    @Test
    void emptyStringEntriesSurviveSavingAndReloading() {
        var file = directory.resolve("lists.cfg").toFile();
        var config = new Configuration(file);
        config.get("spawns", "unrestricted", new String[] {""});
        config.get("spawns", "mixed", new String[] {"first", "", "last", ""});
        config.save();

        config.load();
        assertArrayEquals(new String[] {""}, config.get("spawns", "unrestricted", new String[] {"default"}).getStringList());
        assertArrayEquals(new String[] {"first", "", "last", ""}, config.get("spawns", "mixed", new String[0]).getStringList());
    }

    @Test
    void emptyListsRemainEmptyAcrossReloads() {
        var file = directory.resolve("empty.cfg").toFile();
        var config = new Configuration(file);
        config.get("spawns", "disabled", new String[0]);
        config.get("spawns", "dimensions", new int[] {-1, 0, 1});
        config.save();

        var loaded = new Configuration(file);
        assertArrayEquals(new String[0], loaded.get("spawns", "disabled", new String[] {"default"}).getStringList());
        assertArrayEquals(new int[] {-1, 0, 1}, loaded.get("spawns", "dimensions", new int[0]).getIntList());
    }
}
