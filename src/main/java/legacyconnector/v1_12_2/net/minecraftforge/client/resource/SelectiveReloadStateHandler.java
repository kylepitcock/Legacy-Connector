package legacyconnector.v1_12_2.net.minecraftforge.client.resource;

import java.util.function.Predicate;
import legacyconnector.v1_12_2.net.minecraftforge.common.ForgeModContainer;

/** Forge's current selective-reload context. Native reloads are full unless explicitly scoped. */
public enum SelectiveReloadStateHandler {
    INSTANCE;

    private Predicate<IResourceType> currentPredicate;

    public void beginReload(Predicate<IResourceType> predicate) {
        if (currentPredicate != null) throw new IllegalStateException("Recursive resource reloading detected");
        currentPredicate = predicate;
    }

    public Predicate<IResourceType> get() {
        return currentPredicate != null && ForgeModContainer.selectiveResourceReloadEnabled
                ? currentPredicate : ReloadRequirements.all();
    }

    public void endReload() {
        currentPredicate = null;
    }
}
