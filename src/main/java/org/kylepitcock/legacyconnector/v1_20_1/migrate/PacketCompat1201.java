package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.trading.MerchantOffers;

/** 1.20.1 packet accessors that answer with holders now, and stream methods that became stream codecs. */
public final class PacketCompat1201 {
    private PacketCompat1201() {
    }

    /** {@code ClientboundUpdateMobEffectPacket.getEffect()} returned the effect itself. */
    public static MobEffect effectOf(ClientboundUpdateMobEffectPacket packet) {
        return packet.getEffect().value();
    }

    /** {@code ClientboundRemoveMobEffectPacket.getEffect()}: the packet is a record whose component is a holder now. */
    public static MobEffect effectOf(ClientboundRemoveMobEffectPacket packet) {
        return packet.effect().value();
    }

    /** {@code MerchantOffers.writeToStream(buf)}. */
    public static void writeOffers(MerchantOffers offers, FriendlyByteBuf buf) {
        MerchantOffers.STREAM_CODEC.encode(registryView(buf), offers);
    }

    /** {@code MerchantOffers.createFromStream(buf)}. */
    public static MerchantOffers readOffers(FriendlyByteBuf buf) {
        return MerchantOffers.STREAM_CODEC.decode(registryView(buf));
    }

    /** {@code ParticleArgument.readParticle(reader, particleTypeLookup)}: 1.21.1 takes the whole registry provider. */
    public static ParticleOptions readParticle(StringReader reader, HolderLookup<?> particleTypes) throws CommandSyntaxException {
        return ParticleArgument.readParticle(reader, MigrateContext.provider());
    }

    /** The same bytes and indices as {@code buf}, with the registries the codecs need. */
    private static RegistryFriendlyByteBuf registryView(FriendlyByteBuf buf) {
        return buf instanceof RegistryFriendlyByteBuf r ? r : new RegistryFriendlyByteBuf(buf, MigrateContext.registries());
    }
}
