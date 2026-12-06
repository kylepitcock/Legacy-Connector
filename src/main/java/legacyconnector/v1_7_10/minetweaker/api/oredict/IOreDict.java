package legacyconnector.v1_7_10.minetweaker.api.oredict;

import java.util.List;

public interface IOreDict {
    IOreDictEntry get(String name);
    List<IOreDictEntry> getEntries();
}
