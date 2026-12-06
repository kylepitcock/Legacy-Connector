package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import org.kylepitcock.legacyconnector.core.synth.Synth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Runtime delegation for CraftTweaker 4's ZenScript reflection API without linking CT4 types at compile time. */
final class CraftTweakerReflection1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/1.12.2/CraftTweaker");
    private static final String GLOBAL_REGISTRY = "crafttweaker.zenscript.GlobalRegistry";
    private static final String JAVA_METHOD = "stanhebben.zenscript.type.natives.JavaMethod";
    private static final String STATIC_FIELD_SYMBOL = "stanhebben.zenscript.symbols.SymbolJavaStaticField";

    private CraftTweakerReflection1122() {}

    static void register() {
        Synth.addStaticMethod("crafttweaker.CraftTweakerAPI.getJavaMethod", CraftTweakerReflection1122::getJavaMethod);
        Synth.addStaticMethod("crafttweaker.CraftTweakerAPI.getJavaStaticFieldSymbol", CraftTweakerReflection1122::getJavaStaticFieldSymbol);
    }

    private static Object getJavaMethod(Object[] args) throws Throwable {
        if (args.length < 3 || !(args[0] instanceof Class<?> owner) || !(args[1] instanceof String name)) {
            throw new IllegalArgumentException("CraftTweakerAPI.getJavaMethod requires (Class, String, Class[])");
        }
        if (!(args[2] instanceof Class<?>[] parameters)) {
            throw new IllegalArgumentException("CraftTweakerAPI.getJavaMethod requires a Class[] parameter list");
        }
        ClassLoader loader = loaderFor(owner);
        Object registry = typeRegistry(loader, owner);
        Class<?> javaMethod = legacyClass(JAVA_METHOD, loader, owner);
        Method get = java.util.Arrays.stream(javaMethod.getDeclaredMethods())
                .filter(m -> m.getName().equals("get") && Modifier.isStatic(m.getModifiers()))
                .filter(m -> {
                    Class<?>[] p = m.getParameterTypes();
                    return p.length == 4 && p[0].isInstance(registry) && p[1] == Class.class
                            && p[2] == String.class && p[3] == Class[].class;
                })
                .findFirst().orElseThrow(() -> new NoSuchMethodException(javaMethod.getName() + ".get(ITypeRegistry,Class,String,Class[])") );
        return get.invoke(null, registry, owner, name, parameters);
    }

    private static Object getJavaStaticFieldSymbol(Object[] args) throws Throwable {
        if (args.length < 2 || !(args[0] instanceof Class<?> owner) || !(args[1] instanceof String name)) {
            throw new IllegalArgumentException("CraftTweakerAPI.getJavaStaticFieldSymbol requires (Class, String)");
        }
        Field field;
        try {
            field = org.kylepitcock.legacyconnector.compat.jdk.ReflectionCompat.getField(owner, name);
        } catch (NoSuchFieldException | SecurityException e) {
            return null; // CT4 itself returns null when a public static field is absent.
        }
        if (!Modifier.isStatic(field.getModifiers())) return null;

        ClassLoader loader = loaderFor(owner);
        Object registry = typeRegistry(loader, owner);
        Class<?> symbolClass = legacyClass(STATIC_FIELD_SYMBOL, loader, owner);
        for (Constructor<?> constructor : symbolClass.getConstructors()) {
            Class<?>[] p = constructor.getParameterTypes();
            if (p.length == 3 && p[0] == Class.class && p[1] == Field.class && p[2].isInstance(registry)) {
                return constructor.newInstance(owner, field, registry);
            }
        }
        throw new NoSuchMethodException(symbolClass.getName() + "(Class,Field,ITypeRegistry)");
    }

    private static Object typeRegistry(ClassLoader loader, Class<?> owner) throws Throwable {
        Class<?> global = legacyClass(GLOBAL_REGISTRY, loader, owner);
        Object types = global.getMethod("getTypes").invoke(null);
        if (types == null) throw new IllegalStateException("CraftTweaker 4 GlobalRegistry has no initialized type registry");
        return types;
    }

    private static ClassLoader loaderFor(Class<?> owner) {
        ClassLoader loader = owner.getClassLoader();
        if (loader != null) return loader;
        loader = Thread.currentThread().getContextClassLoader();
        return loader != null ? loader : CraftTweakerReflection1122.class.getClassLoader();
    }

    private static Class<?> legacyClass(String name, ClassLoader loader, Class<?> owner) throws ClassNotFoundException {
        // The same legacy API can be present both as an ordinary 1.12 runtime library and as a
        // side-by-side copy. Pick the copy matching the owner Class to preserve ITypeRegistry and
        // IJavaMethod identity; trying the unrelocated name first can accidentally bind native CT.
        String ownerName = owner.getName();
        String binaryName = name.replace('/', '.');
        String sideBySide = "legacyconnector_relocated.sbs_1_12_2.";
        String candidate = ownerName.startsWith(sideBySide)
                ? sideBySide + binaryName
                : binaryName;
        try {
            return Class.forName(candidate, true, loader);
        } catch (ClassNotFoundException first) {
            String fallback = ownerName.startsWith(sideBySide) ? binaryName : sideBySide + binaryName;
            try {
                return Class.forName(fallback, true, loader);
            } catch (ClassNotFoundException ignored) {
                first.addSuppressed(ignored);
                throw first;
            }
        }
    }
}
