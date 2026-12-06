package legacyconnector.v1_7_10.minetweaker.api.server;

import legacyconnector.v1_7_10.minetweaker.api.player.IPlayer;

/** Command registration of MineTweaker 3, backed by the native CraftTweaker command tree. */
public interface IServer {
    void addCommand(String name, String description, String[] usage, ICommandFunction function, ICommandValidator validator,
                    ICommandTabCompletion completion);
    void addMineTweakerCommand(String name, String[] description, ICommandFunction function);
    boolean isOp(IPlayer player);
    boolean isCommandAdded(String name);
}
