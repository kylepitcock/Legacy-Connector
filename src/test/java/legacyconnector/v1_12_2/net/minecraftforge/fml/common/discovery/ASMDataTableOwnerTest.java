package legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery;

import java.util.Map;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.ASMDataTable.ASMData;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ASMDataTableOwnerTest {
    private final ASMData first = new ASMData(null, "Mod", "pack.First", "pack.First", Map.of("modid", "first"));
    private final ASMData second = new ASMData(null, "Mod", "pack.Second", "pack.Second", Map.of("modid", "second"));

    private static ASMData subscriber(String name) {
        return new ASMData(null, "Mod$EventBusSubscriber", name, name, Map.of());
    }

    @Test void onlyModOwnsSubscribersInOtherPackages() {
        assertEquals("first", ASMDataTable.getOwnerModID(Set.of(first), subscriber("other.Events")));
    }

    @Test void multiModJarRequiresMatchingModClassPrefix() {
        var mods = Set.of(first, second);
        assertEquals("second", ASMDataTable.getOwnerModID(mods, subscriber("pack.Second$Events")));
        assertNull(ASMDataTable.getOwnerModID(mods, subscriber("pack.Unrelated")));
        assertNull(ASMDataTable.getOwnerModID(Set.of(), subscriber("pack.First")));
    }
}
