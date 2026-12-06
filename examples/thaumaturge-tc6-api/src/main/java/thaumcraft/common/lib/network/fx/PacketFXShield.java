package thaumcraft.common.lib.network.fx;

import io.netty.buffer.ByteBuf;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** TC6's directional shield-hit packet, drawn with Thaumaturge's native shield spark. */
public final class PacketFXShield implements IMessage, IMessageHandler<PacketFXShield, IMessage> {
    private int source;
    private int target;

    public PacketFXShield() {}
    public PacketFXShield(int source, int target) {
        this.source = source;
        this.target = target;
    }

    @Override public void fromBytes(ByteBuf buffer) {
        source = buffer.readInt();
        target = buffer.readInt();
    }

    @Override public void toBytes(ByteBuf buffer) {
        buffer.writeInt(source);
        buffer.writeInt(target);
    }

    @Override public IMessage onMessage(PacketFXShield packet, MessageContext context) {
        if (context.side.isClient()) Client.apply(packet.source, packet.target);
        return null;
    }

    private static final class Client {
        static void apply(int source, int target) {
            var client = net.minecraft.client.Minecraft.getInstance();
            client.execute(() -> {
                var level = client.level;
                if (level == null) return;
                var entity = level.getEntity(source);
                if (entity == null) return;
                var center = entity.getBoundingBox().getCenter();
                double radius = Math.max(0.3, entity.getBbWidth() / 2.0);
                var effect = new com.leclowndu93150.thaumaturge.content.particle.ShieldSparkParticleOptions(0x8068ef, 0.95f, 1.0f, 8, 0, true);
                if (target >= 0) {
                    var attacker = level.getEntity(target);
                    var normal = attacker == null ? entity.getLookAngle() : attacker.getBoundingBox().getCenter().subtract(center).normalize();
                    var pos = center.add(normal.scale(radius));
                    level.addParticle(effect, pos.x, pos.y, pos.z, 0, 0, 0);
                } else {
                    if (target == -1 || target == -2)
                        level.addParticle(effect, center.x, center.y - entity.getBbHeight() / 2.0, center.z, 0, 0, 0);
                    if (target == -1 || target == -3)
                        level.addParticle(effect, center.x, center.y + entity.getBbHeight() / 2.0, center.z, 0, 0, 0);
                }
            });
        }
    }
}
