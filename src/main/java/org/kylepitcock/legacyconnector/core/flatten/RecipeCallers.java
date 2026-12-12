package org.kylepitcock.legacyconnector.core.flatten;

/**
 * Whether legacy code is asking "does this stack match that recipe input" rather than "may these two stacks merge". A deepslate ore reads
 * as the ore's own item to legacy code, and stack comparison with tags tells the two apart so that they never merge ({@code mcc$sameVariant}),
 * but a machine recipe written for the ore must accept both: mods match their recipe inputs with the same comparison
 * ({@code ItemStack.areItemStackTagsEqual}, IC2's {@code StackUtil.isStackEqual} behind {@code RecipeInput.matches}). Only asked when the
 * two stacks differ in exactly that way, so the stack walk is rare.
 */
public final class RecipeCallers {
    private static final StackWalker WALKER = StackWalker.getInstance();

    private RecipeCallers() {}

    /** True when one of the nearest frames is a recipe input's {@code matches}, a recipe lookup or a method of a class named for recipes. */
    public static boolean matching() {
        return WALKER.walk(frames -> frames.skip(1).limit(14).anyMatch(f -> {
            String method = f.getMethodName();
            if (method.equals("matches") || method.startsWith("getRecipe") || method.startsWith("findRecipe") || method.startsWith("getMatchingRecipe")) return true;
            String type = f.getClassName();
            if (type.startsWith("legacyconnector.") || type.startsWith("org.kylepitcock.") || type.startsWith("java.") || type.startsWith("net.minecraft.")) return false;
            return type.substring(type.lastIndexOf('.') + 1).contains("Recipe");
        }));
    }
}
