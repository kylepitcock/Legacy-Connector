package org.kylepitcock.legacyconnector.loader.transform.compat;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.transform.LegacyCoreModTransformers.TransformSite;

/** Selects the two original Thaumcraft worldgen anchors for the optional ThaumcraftFix host. */
public final class ThaumcraftFixCoreEvidence {
    private static final String CORE = "thecodex6824.thaumcraftfix.core.ThaumcraftFixCore";
    private static final String EXECUTOR = "thecodex6824.thaumcraftfix.core.TransformerExecutor";
    private static final Set<String> TARGETS = Set.of("thaumcraft.common.world.ThaumcraftWorldGenerator", "thaumcraft.common.world.aura.AuraHandler");
    private record Notification(String owner, Runnable action) {}
    private static final java.util.concurrent.atomic.AtomicReference<Notification> NOTIFICATION = new java.util.concurrent.atomic.AtomicReference<>();
    private ThaumcraftFixCoreEvidence() {}

    public static void clearNotification() { NOTIFICATION.set(null); }

    public static void bindNotification(java.nio.file.Path owner) {
        String normalized = owner.toAbsolutePath().normalize().toString();
        Notification pending = NOTIFICATION.get();
        if (pending == null || pending.owner() != null || !NOTIFICATION.compareAndSet(pending, new Notification(normalized, pending.action())))
            throw new IllegalStateException("no unbound original late-loader notification");
    }

    /** Called by the runtime only after native owner/config evidence has been verified. */
    public static boolean notifyOnce(String owner) {
        Notification pending = NOTIFICATION.get();
        String normalized = java.nio.file.Path.of(owner).toAbsolutePath().normalize().toString();
        if (pending == null || !normalized.equals(pending.owner()) || !NOTIFICATION.compareAndSet(pending, null))
            throw new IllegalStateException("no matching original late-loader notification");
        pending.action().run();
        return true;
    }

    public static boolean eligible(List<LegacyJar> jars) {
        return jars.stream().filter(j -> CORE.equals(j.coreModClass)).count() == 1
                && jars.stream().filter(j -> j.mods.stream().anyMatch(m -> "thaumcraft".equalsIgnoreCase(m.legacyId))).count() == 1;
    }

    public static java.nio.file.Path targetPath(List<LegacyJar> jars) {
        if (!eligible(jars)) return null;
        return jars.stream().filter(j -> j.mods.stream().anyMatch(m -> "thaumcraft".equalsIgnoreCase(m.legacyId)))
                .findFirst().orElseThrow().path;
    }

    public static boolean captureClass(String name) { return name.equals(CORE.replace('.', '/')); }

    /** Calls the mod's original late loader only after its core plugin successfully initializes. */
    public static List<String> captureLate(Object plugin, ClassLoader loader) {
        return captureLate(plugin, loader, List.of());
    }

    public static List<String> captureLate(Object plugin, ClassLoader loader, java.util.Collection<String> presentMods) {
        if (!plugin.getClass().getName().equals(CORE)) return List.of();
        try {
            Class<?> iface = Class.forName("zone.rong.mixinbooter.ILateMixinLoader", false, loader);
            Class<?> context = Class.forName("zone.rong.mixinbooter.Context", false, loader);
            Class<?> type = Class.forName("thecodex6824.thaumcraftfix.mixin.MixinBooterLateMixinLoader", true, loader);
            if (!iface.isAssignableFrom(type)) throw new IllegalStateException("original late loader does not implement its API");
            for (String method : List.of("shouldMixinConfigQueue", "onMixinConfigQueued")) {
                for (Class<?> parameter : List.of(String.class, context)) {
                    var inherited = type.getMethod(method, parameter);
                    if (inherited.getDeclaringClass() != iface || !inherited.isDefault())
                        throw new IllegalStateException("late loader overrides " + method);
                }
            }
            Object callback = type.getConstructor().newInstance();
            Object returned = type.getMethod("getMixinConfigs").invoke(callback);
            if (!(returned instanceof List<?> entries)) throw new IllegalStateException("late loader did not return a list");
            var names = new java.util.ArrayList<String>();
            var should = type.getMethod("shouldMixinConfigQueue", context);
            var notify = type.getMethod("onMixinConfigQueued", context);
            var contextConstructor = context.getConstructor(String.class, java.util.Collection.class);
            var present = List.copyOf(presentMods);
            for (Object entry : entries) {
                if (!(entry instanceof String name) || name.isBlank()
                        || !Boolean.TRUE.equals(should.invoke(callback, contextConstructor.newInstance(name, present))))
                    throw new IllegalStateException("unsupported late mixin request");
                names.add(name);
            }
            var snapshot = List.copyOf(names);
            Runnable action = () -> {
                try {
                    for (String name : snapshot) notify.invoke(callback, contextConstructor.newInstance(name, present));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("original late-loader notification failed", e);
                }
            };
            if (!NOTIFICATION.compareAndSet(null, new Notification(null, action)))
                throw new IllegalStateException("multiple original late-loader instances");
            return List.copyOf(names);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not execute original ThaumcraftFix late mixin loader", e);
        }
    }

    public static Predicate<TransformSite> select(List<LegacyJar> jars) {
        var fixes = jars.stream().filter(j -> CORE.equals(j.coreModClass)).toList();
        var targets = jars.stream().filter(j -> j.mods.stream().anyMatch(m -> "thaumcraft".equalsIgnoreCase(m.legacyId))).toList();
        if (fixes.size() != 1 || targets.size() != 1) return site -> false;
        var fix = fixes.getFirst().path;
        var target = targets.getFirst().path;
        return site -> fix.equals(site.owner()) && target.equals(site.targetOwner())
                && EXECUTOR.equals(site.transformer()) && TARGETS.contains(site.className());
    }
}
