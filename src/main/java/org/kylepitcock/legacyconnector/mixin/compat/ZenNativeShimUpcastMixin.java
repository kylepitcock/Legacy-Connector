package org.kylepitcock.legacyconnector.mixin.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Restore ordinary JVM upcasts when ZenUtils compared a shim class with its bytecode-only mirror. */
@Pseudo
@Mixin(targets = "stanhebben.zenscript.type.ZenType", remap = false)
public abstract class ZenNativeShimUpcastMixin {
    @Inject(method = "canCastImplicit(Lstanhebben/zenscript/type/ZenType;Lstanhebben/zenscript/compiler/IEnvironmentGlobal;)Z",
            at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void legacyconnector$actualShimUpcast(@Coerce Object target, @Coerce Object environment,
                                                  CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() || target == null) return;
        Object source = this;
        if (!legacyconnector$isZenNative(source) && !legacyconnector$isZenNative(target)) return;
        try {
            String fromDesc = String.valueOf(source.getClass().getMethod("toASMType").invoke(source));
            String toDesc = String.valueOf(target.getClass().getMethod("toASMType").invoke(target));
            if (!fromDesc.startsWith("L") || !fromDesc.endsWith(";") || !toDesc.startsWith("L") || !toDesc.endsWith(";")) return;
            String fromName = fromDesc.substring(1, fromDesc.length() - 1).replace('/', '.');
            String toName = toDesc.substring(1, toDesc.length() - 1).replace('/', '.');
            if (!fromName.startsWith("legacyconnector.v1_12_2.") || !toName.startsWith("legacyconnector.v1_12_2.")) return;
            ClassLoader loader = source.getClass().getClassLoader();
            Class<?> fromClass = Class.forName(fromName, false, loader);
            Class<?> toClass = Class.forName(toName, false, loader);
            if (toClass.isAssignableFrom(fromClass)) result.setReturnValue(true);
        } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
            // If either actual class is unavailable, retain the original result.
        }
    }

    @Unique
    private static boolean legacyconnector$isZenNative(Object value) {
        for (Class<?> c = value.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals("youyihj.zenutils.impl.zenscript.nat.ZenTypeJavaNative")) return true;
        }
        return false;
    }
}
