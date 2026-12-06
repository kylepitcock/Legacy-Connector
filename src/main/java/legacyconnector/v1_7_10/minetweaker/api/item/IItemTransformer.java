package legacyconnector.v1_7_10.minetweaker.api.item;

import legacyconnector.v1_7_10.minetweaker.api.player.IPlayer;

public interface IItemTransformer {
    IItemStack transform(IItemStack item, IPlayer byPlayer);
}
