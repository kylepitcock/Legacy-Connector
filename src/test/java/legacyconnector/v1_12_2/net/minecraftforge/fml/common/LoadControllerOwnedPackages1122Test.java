package legacyconnector.v1_12_2.net.minecraftforge.fml.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.common.collect.ListMultimap;
import java.util.List;
import org.junit.jupiter.api.Test;

class LoadControllerOwnedPackages1122Test {
    @Test
    void reflectedIndexContainsInstantiatedOwnersInDiscoveryOrder() throws Exception {
        Object firstMod = new Object();
        Object secondMod = new Object();
        ModContainer first = container("first", firstMod, false, List.of("a.b", "a.b"));
        ModContainer second = container("second", secondMod, false, List.of("a.b", "a.c"));
        ModContainer absent = container("absent", null, false, List.of("a.b"));
        ModContainer immutable = container("immutable", new Object(), true, List.of("a.b"));
        LoadController controller = new LoadController();
        controller.mcc$buildPackageOwners(List.of(first, second, absent, immutable));
        var field = LoadController.class.getDeclaredField("packageOwners");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var owners = (ListMultimap<String, ModContainer>) field.get(controller);
        assertEquals(List.of(first, first, second), owners.get("a.b"));
        assertEquals(List.of(second), owners.get("a.c"));
    }

    private static ModContainer container(String id, Object mod, boolean immutable, List<String> packages) {
        return new ModContainer() {
            @Override public String getModId() { return id; }
            @Override public String getName() { return id; }
            @Override public String getVersion() { return "1"; }
            @Override public java.io.File getSource() { return null; }
            @Override public ModMetadata getMetadata() { return null; }
            @Override public Object getMod() { return mod; }
            @Override public String getDisplayVersion() { return "1"; }
            @Override public java.util.Map<String, String> getCustomModProperties() { return java.util.Map.of(); }
            @Override public boolean isImmutable() { return immutable; }
            @Override public List<String> getOwnedPackages() { return packages; }
        };
    }
}
