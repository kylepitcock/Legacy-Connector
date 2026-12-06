package legacyconnector.v1_12_2.net.minecraftforge.fml.common.asm.transformers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashSet;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.launchwrapper.IClassTransformer;
import legacyconnector.v1_12_2.net.minecraft.launchwrapper.Launch;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.ASMDataTable;

/** The loader has already stripped missing optional interfaces and methods from installed classes.
 * Runtime bytecode consumers asking to apply the Forge transform get those same installed class bytes. */
public final class ModAPITransformer implements IClassTransformer {
    private final Set<String> optionalOwners = new HashSet<>();

    public void initTable(ASMDataTable table) {
        optionalOwners.clear();
        for (String type : new String[] {"Interface", "InterfaceList", "Method"}) {
            for (var data : table.getAll("net.minecraftforge.fml.common.Optional$" + type)) {
                optionalOwners.add(data.getClassName());
            }
        }
    }

    @Override public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || name == null) return basicClass;
        String owner = name.endsWith("$class") ? name.substring(0, name.length() - 6) : name;
        if (!optionalOwners.contains(owner)) return basicClass;
        try {
            byte[] installed = Launch.classLoader.getClassBytes(transformedName);
            return installed != null ? installed : basicClass;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
