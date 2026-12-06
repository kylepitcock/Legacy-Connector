package legacyconnector.v1_7_10.minetweaker.api.item;

import java.util.List;
import legacyconnector.v1_7_10.minetweaker.api.oredict.IOreDictEntry;

public interface IItemDefinition {
    String getId();
    String getName();
    IItemStack makeStack(int meta);
    List<IOreDictEntry> getOres();
}
