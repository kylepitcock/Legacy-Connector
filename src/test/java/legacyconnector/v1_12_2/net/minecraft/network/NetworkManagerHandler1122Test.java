package legacyconnector.v1_12_2.net.minecraft.network;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import legacyconnector.v1_12_2.net.minecraft.network.play.INetHandlerPlayServer;
import legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent;
import org.junit.jupiter.api.Test;

/**
 * {@code NetworkManager.getNetHandler()} on a view made by {@code mcc$of}: mods read it from {@code FMLNetworkEvent.getManager()} to pick the
 * thread a packet runs on ({@code FMLCommonHandler.getWorldThread}), and a null handler sent server packets to the client thread.
 * The client end (it answers {@code MessageContext.clientHandler()}) is not tested here: building that handler initializes client classes,
 * which breaks later tests in the same JVM.
 */
class NetworkManagerHandler1122Test {
    private static final INetHandlerPlayServer HANDLER = new INetHandlerPlayServer() {
        @Override
        public void onDisconnect(ITextComponent reason) {
        }
    };

    @Test
    void aHandlerSetOnTheViewWins() {
        NetworkManager manager = new NetworkManager(EnumPacketDirection.SERVERBOUND);
        manager.setNetHandler(HANDLER);
        assertSame(HANDLER, manager.getNetHandler());
    }

    @Test
    void aServerEndWithoutAPlayerHasNoHandler() {
        NetworkManager view = NetworkManager.mcc$of(new NetworkManager(EnumPacketDirection.SERVERBOUND).mcc$modern());
        assertNull(view.getNetHandler());
    }
}
