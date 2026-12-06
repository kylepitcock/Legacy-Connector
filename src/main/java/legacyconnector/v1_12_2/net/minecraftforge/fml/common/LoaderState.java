package legacyconnector.v1_12_2.net.minecraftforge.fml.common;

import legacyconnector.v1_12_2.net.minecraftforge.fml.common.event.*;

/** FML's loader lifecycle states, and (nested) the per-mod states events report. */
public enum LoaderState {
    NOINIT, LOADING, CONSTRUCTING, PREINITIALIZATION, INITIALIZATION, POSTINITIALIZATION, AVAILABLE, SERVER_ABOUT_TO_START,
    SERVER_STARTING, SERVER_STARTED, SERVER_STOPPING, SERVER_STOPPED, ERRORED;

    public boolean hasEvent() {
        return this != NOINIT && this != LOADING && this != ERRORED;
    }

    public FMLStateEvent getEvent(Object... data) {
        return switch (this) {
            case CONSTRUCTING -> new FMLConstructionEvent(data);
            case PREINITIALIZATION -> new FMLPreInitializationEvent(data);
            case INITIALIZATION -> new FMLInitializationEvent();
            case POSTINITIALIZATION -> new FMLPostInitializationEvent();
            case AVAILABLE -> new FMLLoadCompleteEvent();
            case SERVER_ABOUT_TO_START -> new FMLServerAboutToStartEvent(data);
            case SERVER_STARTING -> new FMLServerStartingEvent(data);
            case SERVER_STARTED -> new FMLServerStartedEvent(data);
            case SERVER_STOPPING -> new FMLServerStoppingEvent(data);
            case SERVER_STOPPED -> new FMLServerStoppedEvent(data);
            default -> null;
        };
    }

    public enum ModState {
        UNLOADED, LOADED, CONSTRUCTED, PREINITIALIZED, INITIALIZED, POSTINITIALIZED, AVAILABLE, DISABLED, ERRORED
    }
}
