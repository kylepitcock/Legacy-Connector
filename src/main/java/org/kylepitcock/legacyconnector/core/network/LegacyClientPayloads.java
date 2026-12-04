package org.kylepitcock.legacyconnector.core.network;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.fml.loading.FMLEnvironment;

/** Serverbound legacy packets use the current client connection, if there is one. */
public final class LegacyClientPayloads {
    private LegacyClientPayloads() {}

    public static void send(CustomPacketPayload payload) {
        if (!FMLEnvironment.dist.isClient()) throw new IllegalStateException("Cannot send serverbound payloads on the server");
        Client.send(payload);
    }

    /* Capture the connection once: it can disappear between a separate check and a send. */
    static <T> void dispatch(Supplier<T> connection, Consumer<T> send) {
        T current = connection.get();
        if (current != null) send.accept(current);
    }

    private static final class Client {
        private static void send(CustomPacketPayload payload) {
            dispatch(() -> net.minecraft.client.Minecraft.getInstance().getConnection(), listener -> listener.send(payload));
        }
    }
}
