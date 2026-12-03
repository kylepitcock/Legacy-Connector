package org.kylepitcock.legacyconnector.v1_12_2.adapter;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemBlock;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import sun.misc.Unsafe;

/** Resolve callback overrides on loaded classes without reflecting over unrelated client-only signatures. */
final class LegacyOverrideLookup1122 {
    private record Signature(String name, String parameters) {}
    private record Index(Map<Signature, List<String>> methods, boolean readable) {}
    private static final ClassValue<Index> INDEX = new ClassValue<>() {
        @Override protected Index computeValue(Class<?> type) { return index(type); }
    };
    private static final ClassValue<Map<Signature, Boolean>> CACHE = new ClassValue<>() {
        @Override protected Map<Signature, Boolean> computeValue(Class<?> type) { return new ConcurrentHashMap<>(); }
    };
    private static final String BREAK_DESCRIPTOR = "(Llegacyconnector/v1_12_2/net/minecraft/world/World;Llegacyconnector/v1_12_2/net/minecraft/util/math/BlockPos;Llegacyconnector/v1_12_2/net/minecraft/block/state/IBlockState;)V";
    private static final String HARVEST_DESCRIPTOR = "(Llegacyconnector/v1_12_2/net/minecraft/world/World;Llegacyconnector/v1_12_2/net/minecraft/entity/player/EntityPlayer;Llegacyconnector/v1_12_2/net/minecraft/util/math/BlockPos;Llegacyconnector/v1_12_2/net/minecraft/block/state/IBlockState;Llegacyconnector/v1_12_2/net/minecraft/tileentity/TileEntity;Llegacyconnector/v1_12_2/net/minecraft/item/ItemStack;)V";
    private static final MethodHandles.Lookup LOOKUP = lookup();
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Overrides1122");
    private static final java.util.concurrent.atomic.AtomicInteger FALLBACKS = new java.util.concurrent.atomic.AtomicInteger();
    private LegacyOverrideLookup1122() {}

    static boolean overrides(Class<?> type, String name, Class<?>... params) {
        Type[] arguments = new Type[params.length];
        for (int i = 0; i < params.length; i++) arguments[i] = Type.getType(params[i]);
        String descriptor = Type.getMethodDescriptor(Type.VOID_TYPE, arguments);
        Signature signature = new Signature(name, descriptor.substring(0, descriptor.indexOf(')') + 1));
        return CACHE.get(type).computeIfAbsent(signature, key -> resolve(type, key));
    }

    private static boolean resolve(Class<?> type, Signature key) {
        Set<String> descriptors = new LinkedHashSet<>();
        boolean unreadable = false;
        boolean pastBase = false;
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            Index index = INDEX.get(c);
            if (!pastBase) unreadable |= !index.readable();
            descriptors.addAll(index.methods().getOrDefault(key, List.of()));
            if (isBase(c)) pastBase = true;
        }
        // These base callbacks replace modern removal/harvest behavior; their known signatures keep the runtime
        // lookup decisive even when a loader does not expose the base class resource.
        if (Block.class.isAssignableFrom(type)) {
            addKnownDescriptor(descriptors, key, "breakBlock", BREAK_DESCRIPTOR);
            addKnownDescriptor(descriptors, key, "harvestBlock", HARVEST_DESCRIPTOR);
        }
        // A dynamically generated class may have no resource, and mixins can introduce entirely new methods.
        if (descriptors.isEmpty()) return fallback(type, key, "signature unavailable");
        if (LOOKUP == null) return fallback(type, key, "method lookup unavailable");
        boolean resolvedBase = false;
        String failureReason = null;
        for (String descriptor : descriptors) {
            try {
                MethodType method = MethodType.fromMethodDescriptorString(descriptor, type.getClassLoader());
                // Looking up each real ancestor also sees through synthesized pass-through classes.
                for (Class<?> c = type; c != null && c != Object.class && !isBase(c); c = c.getSuperclass()) {
                    if (c.getName().startsWith("legacyconnector_synth.")) continue;
                    try {
                        var direct = LOOKUP.revealDirect(LOOKUP.findVirtual(c, key.name(), method));
                        Class<?> declaring = direct.getDeclaringClass();
                        if (!isBase(declaring) && !declaring.getName().startsWith("legacyconnector_synth.")) return true;
                        if (isBase(declaring)) resolvedBase = true;
                    } catch (NoSuchMethodException ignored) {
                        // A source declaration may have been removed or replaced by a transformer.
                    }
                }
            } catch (IllegalAccessException | RuntimeException | LinkageError failure) {
                // Other descriptors may still resolve the actual base callback; avoid enabling a destructive default needlessly.
                if (failureReason == null) failureReason = failure.toString();
            }
        }
        if (resolvedBase) return false;
        if (failureReason != null) return fallback(type, key, failureReason);
        return unreadable ? fallback(type, key, "class resource unavailable") : false;
    }

    private static void addKnownDescriptor(Set<String> out, Signature key, String name, String descriptor) {
        if (key.name().equals(name) && key.parameters().equals(descriptor.substring(0, descriptor.indexOf(')') + 1))) out.add(descriptor);
    }

    private static boolean destructive(Signature key) {
        return key.name().equals("breakBlock") && key.parameters().equals(BREAK_DESCRIPTOR.substring(0, BREAK_DESCRIPTOR.indexOf(')') + 1))
                || key.name().equals("harvestBlock") && key.parameters().equals(HARVEST_DESCRIPTOR.substring(0, HARVEST_DESCRIPTOR.indexOf(')') + 1));
    }

    private static boolean fallback(Class<?> type, Signature key, String reason) {
        boolean useCallback = !destructive(key);
        if (FALLBACKS.incrementAndGet() <= 8) LOG.warn("Cannot determine whether {} overrides {}{}; {}: {}",
                type.getName(), key.name(), key.parameters(), useCallback ? "using callback conservatively" : "using modern destruction path", reason);
        return useCallback;
    }

    private static boolean isBase(Class<?> type) { return type == Block.class || type == Item.class || type == ItemBlock.class; }

    private static Index index(Class<?> type) {
        String name = type.getName().replace('.', '/');
        try (var bytes = type.getResourceAsStream("/" + name + ".class")) {
            if (bytes == null) return new Index(Map.of(), false);
            ClassReader reader = new ClassReader(bytes);
            if (!name.equals(reader.getClassName())) return new Index(Map.of(), false);
            Map<Signature, List<String>> methods = new HashMap<>();
            reader.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if ((access & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) == 0) {
                        Signature key = new Signature(name, descriptor.substring(0, descriptor.indexOf(')') + 1));
                        methods.computeIfAbsent(key, k -> new ArrayList<>()).add(descriptor);
                    }
                    return null;
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return new Index(methods, true);
        } catch (java.io.IOException | RuntimeException | LinkageError ignored) {
            return new Index(Map.of(), false);
        }
    }

    private static MethodHandles.Lookup lookup() {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true);
            Unsafe unsafe = (Unsafe) f.get(null);
            Field impl = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
            return (MethodHandles.Lookup) unsafe.getObject(unsafe.staticFieldBase(impl), unsafe.staticFieldOffset(impl));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }
}
