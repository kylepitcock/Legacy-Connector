package legacyconnector.v1_12_2.net.minecraftforge.fml.common.event;

/** Sent to {@code @Mod.EventHandler} methods right after the mod object is created, before preInit. */
public class FMLConstructionEvent extends FMLStateEvent {
    private final Object[] data;

    /** Keep the no-argument binary descriptor used by the hosted legacy lifecycle. */
    public FMLConstructionEvent() {
        this(new Object[0]);
    }

    public FMLConstructionEvent(Object... data) {
        this.data = data;
    }

    public legacyconnector.v1_12_2.net.minecraftforge.fml.common.ModClassLoader getModClassLoader() {
        return data.length > 0 && data[0] instanceof legacyconnector.v1_12_2.net.minecraftforge.fml.common.ModClassLoader loader
                ? loader : legacyconnector.v1_12_2.net.minecraftforge.fml.common.Loader.instance().getModClassLoader();
    }

    @SuppressWarnings("unchecked")
    public com.google.common.collect.ListMultimap<String, String> getReverseDependencies() {
        return data.length > 2 && data[2] instanceof com.google.common.collect.ListMultimap<?, ?> dependencies
                ? (com.google.common.collect.ListMultimap<String, String>) dependencies
                : com.google.common.collect.ArrayListMultimap.create();
    }

    @Override
    public legacyconnector.v1_12_2.net.minecraftforge.fml.common.LoaderState.ModState getModState() {
        return legacyconnector.v1_12_2.net.minecraftforge.fml.common.LoaderState.ModState.CONSTRUCTED;
    }

    public legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.ASMDataTable getASMHarvestedData() {
        return data.length > 1 && data[1] instanceof legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.ASMDataTable table
                ? table : legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.ASMDataTable.mcc$get();
    }
}
