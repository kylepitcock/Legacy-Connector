package legacyconnector.v1_7_10.minetweaker.api.chat;

/** A chat message; {@link #getInternal()} is the native text component. */
public interface IChatMessage {
    IChatMessage add(IChatMessage other);
    Object getInternal();
}
