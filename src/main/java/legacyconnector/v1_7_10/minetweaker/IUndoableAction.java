package legacyconnector.v1_7_10.minetweaker;

/** MineTweaker 3 action: applied once, optionally undone on script reload. */
public interface IUndoableAction {
    void apply();
    boolean canUndo();
    void undo();
    String describe();
    String describeUndo();
    Object getOverrideKey();
}
