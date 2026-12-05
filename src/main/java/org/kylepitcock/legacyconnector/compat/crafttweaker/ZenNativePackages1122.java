package org.kylepitcock.legacyconnector.compat.crafttweaker;

/** Class/package ambiguity in ZenUtils's segmented native imports. */
public final class ZenNativePackages1122 {
    private static final String SHIM = "legacyconnector.v1_12_2.";

    private ZenNativePackages1122() {}

    public static boolean isPackageOnly(String name) {
        if (name == null || !(name.startsWith("net.minecraft.") || name.startsWith("net.minecraftforge."))) return false;
        String shimName = SHIM + name;
        Module shimModule = ZenNativePackages1122.class.getModule();
        ClassLoader loader = ZenNativePackages1122.class.getClassLoader();
        if (!shimModule.getPackages().contains(shimName) && loader.getDefinedPackage(shimName) == null) return false;
        return !hasClass(shimName, loader) && !hasClass(name, loader);
    }

    private static boolean hasClass(String name, ClassLoader loader) {
        try {
            Class.forName(name, false, loader);
            return true;
        } catch (ClassNotFoundException | LinkageError | SecurityException ignored) {
            return false;
        }
    }
}
