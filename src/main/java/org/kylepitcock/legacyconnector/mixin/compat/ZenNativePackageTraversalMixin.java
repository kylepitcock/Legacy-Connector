package org.kylepitcock.legacyconnector.mixin.compat;

import java.lang.reflect.Constructor;
import org.kylepitcock.legacyconnector.compat.crafttweaker.ZenNativePackages1122;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Treat shim packages as packages only while ZenUtils walks a native import. */
@Pseudo
@Mixin(targets = "youyihj.zenutils.impl.zenscript.nat.PartialJavaNativeClassOrPackage", remap = false)
public abstract class ZenNativePackageTraversalMixin {
    @Shadow @Final private String prefix;

    @Inject(method = "getMember(Lstanhebben/zenscript/util/ZenPosition;Lstanhebben/zenscript/compiler/IEnvironmentGlobal;Ljava/lang/String;)Lstanhebben/zenscript/expression/partial/IPartialExpression;",
            at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void legacyconnector$continuePackage(@Coerce Object position, @Coerce Object environment, String member,
                                                  CallbackInfoReturnable<Object> result) {
        String name = prefix.isEmpty() ? member : prefix + "." + member;
        if (!ZenNativePackages1122.isPackageOnly(name)) return;
        try {
            for (Constructor<?> constructor : getClass().getConstructors()) {
                Class<?>[] params = constructor.getParameterTypes();
                if (params.length == 2 && params[0].isInstance(position) && params[1] == String.class) {
                    result.setReturnValue(constructor.newInstance(position, name));
                    return;
                }
            }
        } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
            // If this ZenUtils version cannot construct a package expression, keep its original behavior.
        }
    }
}
