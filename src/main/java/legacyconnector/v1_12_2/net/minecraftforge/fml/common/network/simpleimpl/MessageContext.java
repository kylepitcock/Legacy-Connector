package legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl;

import legacyconnector.v1_12_2.net.minecraft.network.INetHandler;
import legacyconnector.v1_12_2.net.minecraft.network.NetHandlerPlayServer;
import legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side;

/** Where a message came from: the side handling it and that side's connection handler. */
public class MessageContext {
    /** The player's handler on the server; a client handler (only good for {@code getWorldThread}) on the client. */
    public final INetHandler netHandler;
    public final Side side;

    public MessageContext(INetHandler netHandler, Side side) {
        this.netHandler = netHandler == null ? (side == Side.CLIENT ? clientHandler() : CLIENT_HANDLER) : netHandler;
        this.side = side;
    }

    public MessageContext(Side side, NetHandlerPlayServer serverHandler) {
        this(serverHandler, side);
    }

    public NetHandlerPlayServer getServerHandler() {
        if (side != Side.SERVER) throw new UnsupportedOperationException("Attempt to get server handler on the client side");
        return (NetHandlerPlayServer) netHandler;
    }

    public legacyconnector.v1_12_2.net.minecraft.client.network.NetHandlerPlayClient getClientHandler() {
        if (side != Side.CLIENT) throw new UnsupportedOperationException("Attempt to get client handler on the server side");
        return legacyconnector.v1_12_2.net.minecraft.client.network.NetHandlerPlayClient.mcc$INSTANCE;
    }

    /** The real legacy client connection view, resolved only when handling a client-side message. */
    public static INetHandler clientHandler() {
        return legacyconnector.v1_12_2.net.minecraft.client.network.NetHandlerPlayClient.mcc$INSTANCE;
    }

    /** A lightweight fallback kept for binary compatibility; received client packets use clientHandler(). */
    public static final INetHandler CLIENT_HANDLER = new legacyconnector.v1_12_2.net.minecraft.network.play.INetHandlerPlayClient() {
        @Override
        public void onDisconnect(legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent reason) {
        }
    };
}
