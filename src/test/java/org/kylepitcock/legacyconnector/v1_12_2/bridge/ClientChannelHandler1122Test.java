package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;
import java.util.EnumMap;
import java.util.concurrent.atomic.AtomicReference;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import legacyconnector.v1_12_2.net.minecraft.client.network.NetHandlerPlayClient;
import legacyconnector.v1_12_2.net.minecraft.network.INetHandler;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.FMLEmbeddedChannel;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.NetworkRegistry;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side;
import org.junit.jupiter.api.Test;

class ClientChannelHandler1122Test {
    @Test void incomingClientPacketExposesConcreteHandler() {
        AtomicReference<NetHandlerPlayClient> seen = new AtomicReference<>();
        FMLEmbeddedChannel client = new FMLEmbeddedChannel("test_client_handler", Side.CLIENT,
                new SimpleChannelInboundHandler<FMLProxyPacket>() {
                    @Override protected void channelRead0(ChannelHandlerContext context, FMLProxyPacket packet) {
                        INetHandler handler = context.channel().attr(NetworkRegistry.NET_HANDLER).get();
                        seen.set((NetHandlerPlayClient) handler);
                        assertSame(handler, packet.handler());
                        assertSame(handler, new MessageContext(handler, Side.CLIENT).getClientHandler());
                    }
                });
        EnumMap<Side, FMLEmbeddedChannel> channels = new EnumMap<>(Side.class);
        channels.put(Side.CLIENT, client);
        FmlChannelBridge1122.register("test_client_handler", channels);
        try {
            FmlChannelBridge1122.deliver("test_client_handler", new byte[0], Side.CLIENT, MessageContext.clientHandler());
            assertSame(NetHandlerPlayClient.mcc$INSTANCE, seen.get());
            assertSame(NetHandlerPlayClient.mcc$INSTANCE, new MessageContext((INetHandler) null, Side.CLIENT).netHandler);
        } finally {
            client.finishAndReleaseAll();
        }
    }
}
