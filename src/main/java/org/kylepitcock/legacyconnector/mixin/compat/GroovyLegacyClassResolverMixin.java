package org.kylepitcock.legacyconnector.mixin.compat;

import org.kylepitcock.legacyconnector.compat.groovyscript.GroovyScript1122Compat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Resolve script-declared types, leaving references read from other class files alone. */
@Pseudo
@Mixin(targets = "org.codehaus.groovy.control.ResolveVisitor", remap = false)
public abstract class GroovyLegacyClassResolverMixin {
    @ModifyArg(method = "resolveToOuter(Lorg/codehaus/groovy/ast/ClassNode;)Z",
            at = @At(value = "INVOKE", target = "Lorg/codehaus/groovy/control/ClassNodeResolver;resolveName(Ljava/lang/String;Lorg/codehaus/groovy/control/CompilationUnit;)Lorg/codehaus/groovy/control/ClassNodeResolver$LookupResult;"),
            index = 0, require = 0, remap = false)
    private String legacyconnector$legacyScriptType(String name) {
        return GroovyScript1122Compat.legacyTypeName(name);
    }
}
