package legacyconnector.v1_7_10.minetweaker.api.player;

import legacyconnector.v1_7_10.minetweaker.api.chat.IChatMessage;
import legacyconnector.v1_7_10.minetweaker.api.item.IItemStack;

/** The player a MineTweaker command or transformer sees (subset without the NBT {@code IData} accessors). */
public interface IPlayer {
    String getId();
    String getName();
    void sendChat(IChatMessage message);
    void sendChat(String message);
    int getHotbarSize();
    IItemStack getHotbarStack(int i);
    int getInventorySize();
    IItemStack getInventoryStack(int i);
    IItemStack getCurrentItem();
    boolean isCreative();
    boolean isAdventure();
    void give(IItemStack stack);
    void openBrowser(String url);
    void copyToClipboard(String text);
}
