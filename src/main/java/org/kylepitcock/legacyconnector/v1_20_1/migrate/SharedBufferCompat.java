package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * {@code MultiBufferSource.BufferSource.getBuffer(RenderType)} of a legacy mod. In 1.20.1 every render type that has no fixed buffer shared ONE
 * {@code BufferBuilder}: asking for a second type ended the first batch and re-began the same object, so a mod that fetched two consumers up front
 * ({@code a = source.getBuffer(X); b = source.getBuffer(Y);}) could keep writing to both (everything landed in the last requested type). 1.21.1 gives each
 * request its own builder and ends the previous one, so the first consumer then fails with "Not building!" (Yazz's Dungeons The Sequel, Twisted Warden
 * vomit, #363). The consumers of those shared types are therefore one forwarding object per buffer source that always writes to the builder of the type
 * requested last, the 1.20.1 behaviour. Fixed-buffer types (their own builders in both versions) are returned as they are.
 */
public final class SharedBufferCompat {
    private static final Map<MultiBufferSource.BufferSource, Shared> SHARED = new WeakHashMap<>();

    private SharedBufferCompat() {}

    public static VertexConsumer getBuffer(MultiBufferSource.BufferSource source, RenderType type) {
        VertexConsumer real = source.getBuffer(type);
        if (FixedBuffersView.ofSource(source).containsKey(type)) {
            return real;
        }
        Shared shared;
        synchronized (SHARED) {
            shared = SHARED.computeIfAbsent(source, s -> new Shared());
        }
        shared.target = real;
        return shared;
    }

    /** The one consumer all shared render types of a buffer source hand out; writes go to the builder of the last requested type. */
    private static final class Shared implements VertexConsumer {
        volatile VertexConsumer target;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return target.addVertex(x, y, z);
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return target.setColor(r, g, b, a);
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return target.setUv(u, v);
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return target.setUv1(u, v);
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return target.setUv2(u, v);
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return target.setNormal(x, y, z);
        }
    }
}
