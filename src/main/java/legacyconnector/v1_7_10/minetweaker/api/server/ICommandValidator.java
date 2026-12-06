package legacyconnector.v1_7_10.minetweaker.api.server;

import legacyconnector.v1_7_10.minetweaker.api.player.IPlayer;

public interface ICommandValidator {
    boolean canExecute(IPlayer player);
}
