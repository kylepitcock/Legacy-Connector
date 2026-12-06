package legacyconnector.v1_12_2.net.minecraft.util;

/** The 1.12 lazy value, including caching of null and failed initializations. */
public abstract class LazyLoadBase<T> {
    private T value;
    private boolean isLoaded;

    protected abstract T load();

    public T getValue() {
        if (!isLoaded) {
            isLoaded = true;
            value = load();
        }
        return value;
    }
}
