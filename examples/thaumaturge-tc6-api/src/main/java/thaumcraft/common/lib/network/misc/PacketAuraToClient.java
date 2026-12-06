package thaumcraft.common.lib.network.misc;

import io.netty.buffer.ByteBuf;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import thaumcraft.common.world.aura.AuraChunk;

/** TC6's recipient-local aura snapshot. The original format identifies the recipient's current chunk implicitly. */
public final class PacketAuraToClient implements IMessage, IMessageHandler<PacketAuraToClient, IMessage> {
    private short base;
    private float vis;
    private float flux;

    public PacketAuraToClient() {}

    public PacketAuraToClient(AuraChunk chunk) {
        base = chunk.getBase();
        vis = chunk.getVis();
        flux = chunk.getFlux();
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeShort(base);
        buffer.writeFloat(vis);
        buffer.writeFloat(flux);
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        base = buffer.readShort();
        vis = buffer.readFloat();
        flux = buffer.readFloat();
    }

    @Override
    public IMessage onMessage(PacketAuraToClient packet, MessageContext context) {
        if (context.side.isClient()) Client.apply(packet);
        return null;
    }

    private static final class Client {
        static void apply(PacketAuraToClient packet) {
            var minecraft = net.minecraft.client.Minecraft.getInstance();
            minecraft.execute(() -> {
                if (minecraft.player != null) {
                    com.leclowndu93150.thaumaturge.client.aura.ClientAuraCache.put(
                            minecraft.player.chunkPosition(), packet.base, packet.vis, packet.flux);
                }
            });
        }
    }
}
