package org.kylepitcock.legacyconnector.compat.jdk;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.Set;
import sun.misc.Unsafe;

/**
 * Restores the classic "make a final field writable" reflection hack.
 *
 * <p>Java 8 mods did {@code Field m = Field.class.getDeclaredField("modifiers"); m.setInt(f, f.getModifiers() & ~FINAL);
 * f.set(null, value)}. Since Java 12 {@code modifiers} is hidden, and since Java 18 static finals cannot be
 * written reflectively at all. The transformer redirects those calls here; writes to final fields that the JVM
 * refuses fall back to {@link Unsafe}.</p>
 */
@SuppressWarnings({"deprecation", "removal"})
public final class ReflectionCompat {
    /** Lets a shim keep a reflected legacy field in sync with its native backing object. */
    public interface FieldSync {
        void mcc$beforeFieldRead(Field field);
        void mcc$afterFieldWrite(Field field);
    }

    private static void afterFieldWrite(Field field, Object target) {
        if (target instanceof FieldSync sync) sync.mcc$afterFieldWrite(field);
    }
    private static final Unsafe UNSAFE;
    /** Stand-in returned for {@code Field.class.getDeclaredField("modifiers")}. */
    @SuppressWarnings("unused")
    private static int modifiers;
    private static final Field MODIFIERS_PLACEHOLDER;
    // Field.equals compares the represented member, but the Java 8 modifiers hack modified
    // only the particular Field object. Do not change the view of independently obtained Fields.
    private static final ReferenceQueue<Field> MODIFIER_QUEUE = new ReferenceQueue<>();
    private static final Set<FieldRef> UNFINALIZED = new HashSet<>();
    private static final class FieldRef extends WeakReference<Field> {
        final int hash;
        FieldRef(Field field, ReferenceQueue<Field> queue) { super(field, queue); hash = System.identityHashCode(field); }
        @Override public int hashCode() { return hash; }
        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof FieldRef ref)) return false;
            Field field = get();
            return field != null && field == ref.get();
        }
    }
    private static void expungeUnfinalized() {
        for (var ref = MODIFIER_QUEUE.poll(); ref != null; ref = MODIFIER_QUEUE.poll()) UNFINALIZED.remove(ref);
    }
    private static synchronized boolean isUnfinalized(Field field) {
        expungeUnfinalized();
        return UNFINALIZED.contains(new FieldRef(field, null));
    }

    static {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            UNSAFE = (Unsafe) f.get(null);
            MODIFIERS_PLACEHOLDER = ReflectionCompat.class.getDeclaredField("modifiers");
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private ReflectionCompat() {}

    private static final java.util.concurrent.atomic.AtomicInteger INVOCATION_FAILURES = new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger MODULE_OPENS = new java.util.concurrent.atomic.AtomicInteger();

    /** Method.invoke that records what an InvocationTargetException wraps (callers often log only the wrapper). */
    public static Object invoke(java.lang.reflect.Method method, Object target, Object... args)
            throws IllegalAccessException, java.lang.reflect.InvocationTargetException {
        // the stand-in for LaunchWrapper's runTransformers handed out by getDeclaredMethod: nothing is left to transform
        if (method.equals(RUN_TRANSFORMERS) && !(method.getDeclaringClass().isInstance(target))) return args[2];
        args = adaptResourceLocationToResourceKey(method, args);
        try {
            return restoreModuleReaderList(method, target, args, method.invoke(target, args));
        } catch (IllegalAccessException inaccessible) {
            // Java 8 had no module boundary. A legacy Method.invoke call can target a public method on a
            // non-public helper class in a named dependency module (ClassGraph's AntClassLoaderHandler is
            // one example). The original caller lived in that module; this redirect lives in the connector
            // module, so retry after opening only the declaring package to this compatibility helper.
            if (!openDeclaringPackage(method.getDeclaringClass())) throw inaccessible;
            if (!method.trySetAccessible()) throw inaccessible;
            return restoreModuleReaderList(method, target, args, method.invoke(target, args));
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() != null && INVOCATION_FAILURES.incrementAndGet() <= 40) {
                // mods' event dispatchers swallow these: name the root cause and where it happened
                Throwable root = e.getCause();
                while (root.getCause() != null && root.getCause() != root) root = root.getCause();
                StringBuilder at = new StringBuilder();
                int shown = 0;
                for (StackTraceElement f : root.getStackTrace()) {
                    String c = f.getClassName();
                    if (shown > 0 && (c.startsWith("java.") || c.startsWith("jdk.") || c.startsWith("com.google."))) continue;
                    at.append(" at ").append(f.getClassName()).append('.').append(f.getMethodName()).append(':').append(f.getLineNumber());
                    if (++shown == 4) break;
                }
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Reflection").info("{}.{} threw {}{}", method.getDeclaringClass().getName(), method.getName(),
                        e.getCause().toString(), root == e.getCause() ? "" : " (root: " + root + at + ")");
            }
            throw e;
        }
    }

    /** SecureJarHandler's module reader currently returns null from list(), although the JDK contract
     * requires a stream. Older scanning libraries use this reflective call to discover annotated classes.
     * Enumerate the very same mounted SecureJar, including its union and filtering semantics. */
    private static Object restoreModuleReaderList(java.lang.reflect.Method method, Object target, Object[] args, Object result)
            throws java.lang.reflect.InvocationTargetException {
        if (result != null || target == null || !method.getName().equals("list") || (args != null && args.length != 0)
                || !target.getClass().getName().equals("cpw.mods.cl.JarModuleFinder$JarModuleReader")) return result;
        try {
            Field readerJar = target.getClass().getDeclaredField("jar");
            Object provider = UNSAFE.getObject(target, UNSAFE.objectFieldOffset(readerJar));
            if (provider == null) return null;
            cpw.mods.jarhandling.SecureJar owner = null;
            for (Field field : provider.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || !cpw.mods.jarhandling.SecureJar.class.isAssignableFrom(field.getType())) continue;
                if (!openDeclaringPackage(field.getDeclaringClass()) || !field.trySetAccessible()) return null;
                Object value = field.get(provider);
                if (value instanceof cpw.mods.jarhandling.SecureJar jar && jar.moduleDataProvider() == provider) {
                    if (owner != null && owner != jar) return null;
                    owner = jar;
                }
            }
            if (owner == null) return null;
            // VirtualJar's provider has no resources: both findFile and open return Optional.empty().
            if (owner.getClass() == cpw.mods.jarhandling.VirtualJar.class) return java.util.stream.Stream.empty();
            java.nio.file.Path root = owner.getRootPath();
            try (var files = java.nio.file.Files.walk(root)) {
                return files.filter(java.nio.file.Files::isRegularFile)
                        .map(path -> root.relativize(path).toString().replace('\\', '/')).toList().stream();
            }
        } catch (ReflectiveOperationException | java.io.IOException | RuntimeException e) {
            throw new java.lang.reflect.InvocationTargetException(e);
        }
    }

    /** A reflected legacy call may still pass an id where the modern method now accepts its registry key. */
    private static Object[] adaptResourceLocationToResourceKey(java.lang.reflect.Method method, Object[] args) {
        if (args == null || args.length == 0) return args;
        Class<?>[] parameters = method.getParameterTypes();
        if (parameters.length != args.length) return args;
        java.lang.reflect.Type[] genericParameters = null;
        Object[] adapted = null;
        for (int i = 0; i < parameters.length; i++) {
            if (parameters[i] != net.minecraft.resources.ResourceKey.class || !(args[i] instanceof net.minecraft.resources.ResourceLocation id)) continue;
            if (genericParameters == null) genericParameters = method.getGenericParameterTypes();
            java.lang.reflect.Type generic = genericParameters[i];
            if (!(generic instanceof java.lang.reflect.ParameterizedType parameterized)
                    || parameterized.getActualTypeArguments().length != 1
                    || !(parameterized.getActualTypeArguments()[0] instanceof Class<?> registryType)) continue;
            net.minecraft.resources.ResourceKey<?> key = registryKey(registryType, id);
            if (key == null) continue;
            if (adapted == null) adapted = args.clone();
            adapted[i] = key;
        }
        return adapted == null ? args : adapted;
    }

    private static net.minecraft.resources.ResourceKey<?> registryKey(Class<?> registryType, net.minecraft.resources.ResourceLocation id) {
        if (registryType == net.minecraft.world.level.storage.loot.LootTable.class)
            return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, id);
        return null;
    }

    private static boolean openDeclaringPackage(Class<?> owner) {
        Module target = owner.getModule();
        Module recipient = ReflectionCompat.class.getModule();
        String packageName = owner.getPackageName();
        if (!target.isNamed() || target.isOpen(packageName, recipient)) return true;
        try {
            Field lookupField = java.lang.invoke.MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
            java.lang.invoke.MethodHandles.Lookup trusted = (java.lang.invoke.MethodHandles.Lookup) UNSAFE.getObject(
                    UNSAFE.staticFieldBase(lookupField), UNSAFE.staticFieldOffset(lookupField));
            java.lang.invoke.MethodHandle addOpens = trusted.findVirtual(Module.class, "implAddOpens",
                    java.lang.invoke.MethodType.methodType(void.class, String.class, Module.class));
            addOpens.invoke(target, packageName, recipient);
            if (MODULE_OPENS.incrementAndGet() <= 16) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Reflection").info(
                        "Opened {} in {} to the legacy reflection bridge", packageName, target.getName());
            }
            return target.isOpen(packageName, recipient);
        } catch (Throwable denied) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Reflection").warn(
                    "Cannot reproduce legacy reflective access to {}.{} in module {}",
                    packageName, owner.getSimpleName(), target.getName(), denied);
            return false;
        }
    }

    private static final java.lang.reflect.Method RUN_TRANSFORMERS = runTransformers();
    private static final java.util.concurrent.atomic.AtomicInteger NULLED_STATICS = new java.util.concurrent.atomic.AtomicInteger();

    private static java.lang.reflect.Method runTransformers() {
        try {
            return legacyconnector.v1_7_10.net.minecraft.launchwrapper.LaunchClassLoader.class.getDeclaredMethod("runTransformers", String.class, String.class, byte[].class);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * Legacy mods found LaunchWrapper's class loader under their classes and called its private {@code runTransformers} on
     * class bytes they generated (AE2's multipart layers); the modern loader has no such method, so ours stands in.
     */
    public static java.lang.reflect.Method getDeclaredMethod(Class<?> owner, String name, Class<?>... types) throws NoSuchMethodException {
        try {
            return owner.getDeclaredMethod(name, types);
        } catch (NoSuchMethodException e) {
            if (RUN_TRANSFORMERS != null && name.equals("runTransformers") && ClassLoader.class.isAssignableFrom(owner)) return RUN_TRANSFORMERS;
            String mcp = SrgNames.method(owner, name);
            if (mcp != null) {
                try {
                    return owner.getDeclaredMethod(mcp, types);
                } catch (NoSuchMethodException ignored) {
                    // report the name the mod asked for
                }
            }
            java.lang.reflect.Method notch = notchMethod(owner, name, true, types);
            if (notch != null) return notch;
            throw e;
        }
    }

    private static final String[] LEGACY_ROOTS = {"net.minecraft.", "net.minecraftforge.", "cpw.mods.fml."};
    private static final String[] API_1122 = {"legacyconnector.v1_12_2.", "legacyconnector_synth.v1_12_2."};

    /**
     * {@code Class.forName} of a legacy mod. Class names in string constants were relocated by the loader; a name put together at run time (read from the
     * mod's access transformer file, a config, a network message) still is the legacy one, so when the plain lookup fails a game or loader class is looked up
     * in the API of the caller's Minecraft version. A class that version never had stays absent.
     */
    public static Class<?> forName(String name) throws ClassNotFoundException {
        Class<?> caller = Reflection.getCallerClass(2);
        return forName(name, true, caller == null ? ReflectionCompat.class.getClassLoader() : caller.getClassLoader(), caller);
    }

    public static Class<?> forName(String name, boolean initialize, ClassLoader loader) throws ClassNotFoundException {
        return forName(name, initialize, loader, Reflection.getCallerClass(2));
    }

    private static Class<?> forName(String name, boolean initialize, ClassLoader loader, Class<?> caller) throws ClassNotFoundException {
        // A legacy name built at run time (an access transformer line, a config) means the legacy class: where the host has a class of the same name
        // (net.minecraft.client.Minecraft) the plain lookup would hand out the modern one, which lacks the legacy members.
        if (name != null && isLegacyRoot(name) && !name.startsWith("legacyconnector")) {
            for (String prefix : legacyApiOf(caller)) {
                try {
                    return Class.forName(prefix + name, initialize, ReflectionCompat.class.getClassLoader());
                } catch (ClassNotFoundException | LinkageError ignored) {
                    // not in the shim: the plain lookup below
                }
            }
        }
        try {
            return Class.forName(name, initialize, loader);
        } catch (ClassNotFoundException e) {
            if (name != null && isLegacyRoot(name)) {
                for (String prefix : legacyApiOf(caller)) {
                    try {
                        return Class.forName(prefix + name, initialize, ReflectionCompat.class.getClassLoader());
                    } catch (ClassNotFoundException | LinkageError ignored) {
                        // next root; the mod gets the failure for the name it asked for
                    }
                }
            }
            throw e;
        }
    }

    private static boolean isLegacyRoot(String name) {
        for (String root : LEGACY_ROOTS) if (name.startsWith(root)) return true;
        return false;
    }

    /** The package roots of the legacy API the calling mod class was translated against (none for a version that keeps Minecraft's own names). */
    private static String[] legacyApiOf(Class<?> caller) {
        String family = null;
        boolean has1710 = false, has1122 = false;
        java.security.CodeSource source = caller == null ? null : caller.getProtectionDomain().getCodeSource();
        for (org.kylepitcock.legacyconnector.core.LegacyModRecord rec : org.kylepitcock.legacyconnector.core.LegacyMods.all()) {
            String f = org.kylepitcock.legacyconnector.core.LegacyMods.family(rec.version);
            has1710 |= "1.7.10".equals(f);
            has1122 |= "1.12.2".equals(f);
            if (family == null && source != null && rec.mainClass != null
                    && java.util.Objects.equals(source, rec.mainClass.getProtectionDomain().getCodeSource())) family = f;
        }
        if ("1.7.10".equals(family)) return LegacyPrefixes.API_1710;
        if ("1.12.2".equals(family)) return API_1122;
        if (family != null) return new String[0];
        // A library jar without a mod class: the versions of the pack that have such an API.
        if (has1710 && !has1122) return LegacyPrefixes.API_1710;
        if (has1122 && !has1710) return API_1122;
        return new String[0];
    }

    /*
     * Production mods reflect on game classes with SRG names (FMLForgePlugin.RUNTIME_DEOBF is true, as in a real 1.7.10
     * client: DragonAPI's ReikaObfuscationHelper picks "func_..." names by it). Literal SRG ids were renamed by the loader;
     * names built at run time are mapped here when the plain lookup fails, then looked up again the same way.
     */

    /**
     * Libraries of the 1.4.7-1.6.4 coremod era (CodeChickenLib's ObfMapping, which ForgeMultipart reads {@code TileEntity.classToNameMap} with) ask for
     * game members by their notch names, as the obfuscated game they were written for has them. Not a mapping the layer can pretend away: the shim has
     * MCP names, so a failed short name is translated with the loader's notch tables ({@link NotchNames}).
     */
    private static boolean maybeNotch(String name) {
        return name.length() <= 3 && !name.isEmpty();
    }

    private static Field notchField(Class<?> owner, String name, boolean declared) {
        if (!maybeNotch(name)) return null;
        String mcp = NotchNames.field(owner, name);
        if (mcp == null) return null;
        try {
            if (declared) return owner.getDeclaredField(mcp);
            return owner.getField(mcp);
        } catch (NoSuchFieldException e) {
            return null;
        }
    }

    private static java.lang.reflect.Method notchMethod(Class<?> owner, String name, boolean declared, Class<?>[] types) {
        if (!maybeNotch(name)) return null;
        for (String mcp : NotchNames.methods(owner, name)) {
            try {
                return declared ? owner.getDeclaredMethod(mcp, types) : owner.getMethod(mcp, types);
            } catch (NoSuchMethodException next) {
                // another overload
            }
        }
        return null;
    }

    public static Field getDeclaredField(Class<?> owner, String name) throws NoSuchFieldException {
        if (owner == Field.class && name.equals("modifiers")) return MODIFIERS_PLACEHOLDER;
        try {
            return owner.getDeclaredField(name);
        } catch (NoSuchFieldException e) {
            String mcp = SrgNames.field(owner, name);
            if (mcp != null) {
                try {
                    return owner.getDeclaredField(mcp);
                } catch (NoSuchFieldException ignored) {
                    // report the name the mod asked for
                }
            }
            Field notch = notchField(owner, name, true);
            if (notch != null) return notch;
            throw e;
        }
    }

    public static Field getField(Class<?> owner, String name) throws NoSuchFieldException {
        try {
            return owner.getField(name);
        } catch (NoSuchFieldException e) {
            String mcp = SrgNames.field(owner, name);
            if (mcp != null) {
                try {
                    return owner.getField(mcp);
                } catch (NoSuchFieldException ignored) {
                    // report the name the mod asked for
                }
            }
            Field notch = notchField(owner, name, false);
            if (notch != null) return notch;
            throw e;
        }
    }

    /**
     * {@code Class.getFields()}: the shim's access widener makes the private fields of shim classes public, so a legacy subclass
     * of e.g. {@code AchievementPage} would list their instance fields, which a mod looping over the fields with {@code get(null)}
     * (Lion King's achievement list) trips over. Instance fields declared by shim classes are left out, as they were private.
     */
    public static Field[] getFields(Class<?> owner) {
        Field[] all = owner.getFields();
        java.util.ArrayList<Field> kept = new java.util.ArrayList<>(all.length);
        for (Field f : all) {
            String declaring = f.getDeclaringClass().getName();
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())
                    && (declaring.startsWith("legacyconnector.") || declaring.startsWith("legacyconnector_synth."))) continue;
            kept.add(f);
        }
        return kept.toArray(new Field[0]);
    }

    /**
     * {@code Class.getMethods()} on a dedicated server. FML stripped {@code @SideOnly(CLIENT)} members when it loaded a class, so
     * reflecting over a mod's interface never met client types; here the members stay and resolving one whose signature names a
     * client-only class fails for the whole call (Logistics Pipes builds its proxy wrappers from {@code getMethods()}). On such a
     * failure the methods are listed without the client-only ones, which is what the stripped class had.
     */
    public static java.lang.reflect.Method[] getMethods(Class<?> owner) {
        try {
            return owner.getMethods();
        } catch (LinkageError | RuntimeException e) {
            return strippedMethods(owner, true, e);
        }
    }

    /** {@code Class.getDeclaredMethods()}, see {@link #getMethods}. */
    public static java.lang.reflect.Method[] getDeclaredMethods(Class<?> owner) {
        try {
            return owner.getDeclaredMethods();
        } catch (LinkageError | RuntimeException e) {
            return strippedMethods(owner, false, e);
        }
    }

    private static java.lang.reflect.Method[] strippedMethods(Class<?> owner, boolean inherited, Throwable failure) {
        java.util.LinkedHashMap<String, java.lang.reflect.Method> kept = new java.util.LinkedHashMap<>();
        java.util.ArrayDeque<Class<?>> todo = new java.util.ArrayDeque<>();
        java.util.Set<Class<?>> seen = new HashSet<>();
        todo.add(owner);
        try {
            while (!todo.isEmpty()) {
                Class<?> k = todo.poll();
                if (!seen.add(k)) continue;
                collectUnstripped(k, inherited, kept);
                if (inherited) {
                    if (k.getSuperclass() != null) todo.add(k.getSuperclass());
                    java.util.Collections.addAll(todo, k.getInterfaces());
                }
            }
        } catch (java.io.IOException | RuntimeException | LinkageError e) {
            // cannot read the class files: the original failure is the answer
            if (failure instanceof Error err) throw err;
            throw (RuntimeException) failure;
        }
        return kept.values().toArray(new java.lang.reflect.Method[0]);
    }

    private static void collectUnstripped(Class<?> k, boolean publicOnly, java.util.Map<String, java.lang.reflect.Method> out) throws java.io.IOException {
        String resource = k.getName().replace('.', '/') + ".class";
        ClassLoader loader = k.getClassLoader() != null ? k.getClassLoader() : ClassLoader.getSystemClassLoader();
        byte[] bytes;
        try (java.io.InputStream in = loader.getResourceAsStream(resource)) {
            if (in == null) return;
            bytes = in.readAllBytes();
        }
        var reader = new org.objectweb.asm.ClassReader(bytes);
        var node = new org.objectweb.asm.tree.ClassNode();
        reader.accept(node, org.objectweb.asm.ClassReader.SKIP_CODE | org.objectweb.asm.ClassReader.SKIP_DEBUG | org.objectweb.asm.ClassReader.SKIP_FRAMES);
        for (var m : node.methods) {
            if (publicOnly && (m.access & org.objectweb.asm.Opcodes.ACC_PUBLIC) == 0) continue;
            if (m.name.equals("<init>") || m.name.equals("<clinit>")) continue;
            if (clientOnly(m.visibleAnnotations)) continue;
            try {
                java.util.ArrayList<Class<?>> types = new java.util.ArrayList<>();
                for (var t : org.objectweb.asm.Type.getArgumentTypes(m.desc)) types.add(classOf(t, loader));
                java.lang.reflect.Method method = k.getDeclaredMethod(m.name, types.toArray(new Class<?>[0]));
                out.putIfAbsent(m.name + m.desc, method);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                // a signature this environment cannot resolve: the member is not there for the mod either
            }
        }
    }

    private static boolean clientOnly(java.util.List<org.objectweb.asm.tree.AnnotationNode> annotations) {
        if (annotations == null) return false;
        for (var a : annotations) {
            if (!a.desc.endsWith("/SideOnly;") && !a.desc.endsWith("/OnlyIn;")) continue;
            if (a.values == null) continue;
            for (int i = 0; i + 1 < a.values.size(); i += 2) {
                if (a.values.get(i + 1) instanceof String[] e && e.length == 2 && "CLIENT".equals(e[1])) return true;
            }
        }
        return false;
    }

    private static Class<?> classOf(org.objectweb.asm.Type t, ClassLoader loader) throws ClassNotFoundException {
        return switch (t.getSort()) {
            case org.objectweb.asm.Type.BOOLEAN -> boolean.class;
            case org.objectweb.asm.Type.BYTE -> byte.class;
            case org.objectweb.asm.Type.CHAR -> char.class;
            case org.objectweb.asm.Type.SHORT -> short.class;
            case org.objectweb.asm.Type.INT -> int.class;
            case org.objectweb.asm.Type.FLOAT -> float.class;
            case org.objectweb.asm.Type.LONG -> long.class;
            case org.objectweb.asm.Type.DOUBLE -> double.class;
            case org.objectweb.asm.Type.ARRAY -> Class.forName(t.getDescriptor().replace('/', '.'), false, loader);
            default -> Class.forName(t.getClassName(), false, loader);
        };
    }

    public static java.lang.reflect.Method getMethod(Class<?> owner, String name, Class<?>... types) throws NoSuchMethodException {
        try {
            return owner.getMethod(name, types);
        } catch (NoSuchMethodException e) {
            String mcp = SrgNames.method(owner, name);
            if (mcp != null) {
                try {
                    return owner.getMethod(mcp, types);
                } catch (NoSuchMethodException ignored) {
                    // report the name the mod asked for
                }
            }
            java.lang.reflect.Method notch = notchMethod(owner, name, false, types);
            if (notch != null) return notch;
            throw e;
        }
    }

    /** Recreate setters for the JDK 8 modifiers field and for a Field explicitly made non-final. */
    public static java.lang.invoke.MethodHandle unreflectSetter(java.lang.invoke.MethodHandles.Lookup lookup, Field field)
            throws IllegalAccessException {
        java.util.Objects.requireNonNull(lookup);
        java.util.Objects.requireNonNull(field);
        try {
            if (field.equals(MODIFIERS_PLACEHOLDER)) {
                lookup.unreflectSetter(field); // retain caller access and accessibility checks
                return java.lang.invoke.MethodHandles.lookup().findStatic(ReflectionCompat.class, "setModifierBits",
                        java.lang.invoke.MethodType.methodType(void.class, Field.class, int.class));
            }
            if (!isUnfinalized(field) || !Modifier.isFinal(field.getModifiers())) return lookup.unreflectSetter(field);
            try {
                return lookup.unreflectSetter(field);
            } catch (IllegalAccessException finalDenied) {
                // Reading has the same member visibility requirement as writing a non-final field.
                // If this fails, retain the original setter failure instead of broadening access.
                java.lang.invoke.MethodHandle getter;
                try { getter = lookup.unreflectGetter(field); }
                catch (IllegalAccessException inaccessible) { throw finalDenied; }
                var setter = java.lang.invoke.MethodHandles.lookup().findStatic(ReflectionCompat.class, "set",
                        java.lang.invoke.MethodType.methodType(void.class, Field.class, Object.class, Object.class));
                setter = java.lang.invoke.MethodHandles.insertArguments(setter, 0, field);
                if (Modifier.isStatic(field.getModifiers())) {
                    setter = java.lang.invoke.MethodHandles.insertArguments(setter, 0, new Object[] { null });
                    return setter.asType(java.lang.invoke.MethodType.methodType(void.class, field.getType()));
                }
                return setter.asType(java.lang.invoke.MethodType.methodType(void.class, getter.type().parameterType(0), field.getType()));
            }
        } catch (NoSuchMethodException impossible) {
            throw new AssertionError(impossible);
        }
    }

    public static int getModifiers(Field field) {
        int modifiers = field.getModifiers();
        return isUnfinalized(field) ? modifiers & ~Modifier.FINAL : modifiers;
    }

    private static synchronized void setModifierBits(Field field, int value) {
        java.util.Objects.requireNonNull(field);
        expungeUnfinalized();
        if ((value & Modifier.FINAL) == 0) UNFINALIZED.add(new FieldRef(field, MODIFIER_QUEUE));
        else UNFINALIZED.remove(new FieldRef(field, null));
    }

    public static void setInt(Field field, Object target, int value) throws IllegalAccessException {
        if (field.equals(MODIFIERS_PLACEHOLDER)) {
            if (target instanceof Field f) setModifierBits(f, value);
            return;
        }
        try {
            field.setInt(target, value);
        } catch (IllegalAccessException e) {
            if (!unsafePut(field, target, value)) throw e;
        }
        afterFieldWrite(field, target);
    }

    public static void set(Field field, Object target, Object value) throws IllegalAccessException {
        if (value == null && target == null && field.getDeclaringClass().getName().startsWith("legacyconnector.") && NULLED_STATICS.incrementAndGet() <= 5) {
            // a mod clearing a game static (Biomes O' Plenty's vanilla biomes): name who did it
            StackTraceElement[] st = new Throwable().getStackTrace();
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Reflection").info("{}.{} set to null by {}", field.getDeclaringClass().getName(), field.getName(),
                    st.length > 1 ? st[1] : "?");
        }
        java.lang.reflect.Method setter = virtualAccessor(field, true);
        if (setter != null) {
            invokeVirtual(setter, field, target, value);
            return;
        }
        try {
            field.set(target, value);
        } catch (IllegalAccessException e) {
            if (!unsafePut(field, target, value)) throw e;
        }
        afterFieldWrite(field, target);
    }

    public static void setBoolean(Field field, Object target, boolean value) throws IllegalAccessException {
        try {
            field.setBoolean(target, value);
        } catch (IllegalAccessException e) {
            if (!unsafePut(field, target, value)) throw e;
        }
    }

    public static void setLong(Field field, Object target, long value) throws IllegalAccessException {
        try {
            field.setLong(target, value);
        } catch (IllegalAccessException e) {
            if (!unsafePut(field, target, value)) throw e;
        }
        afterFieldWrite(field, target);
    }

    public static void setFloat(Field field, Object target, float value) throws IllegalAccessException {
        try {
            field.setFloat(target, value);
        } catch (IllegalAccessException e) {
            if (!unsafePut(field, target, value)) throw e;
        }
        afterFieldWrite(field, target);
    }

    public static void setDouble(Field field, Object target, double value) throws IllegalAccessException {
        try {
            field.setDouble(target, value);
        } catch (IllegalAccessException e) {
            if (!unsafePut(field, target, value)) throw e;
        }
    }

    /** Writes a final field the JVM refused to write. Only used for fields that are actually final. */
    private static boolean unsafePut(Field field, Object target, Object value) {
        // Reached when the JVM refused the write: a final field, or a private field of a JDK class.
        if (!isStaticOk(field, target)) return false;
        boolean isStatic = Modifier.isStatic(field.getModifiers());
        Object base = isStatic ? UNSAFE.staticFieldBase(field) : target;
        long offset = isStatic ? UNSAFE.staticFieldOffset(field) : UNSAFE.objectFieldOffset(field);
        Class<?> t = field.getType();
        if (t == int.class) UNSAFE.putIntVolatile(base, offset, ((Number) value).intValue());
        else if (t == long.class) UNSAFE.putLongVolatile(base, offset, ((Number) value).longValue());
        else if (t == boolean.class) UNSAFE.putBooleanVolatile(base, offset, (Boolean) value);
        else if (t == float.class) UNSAFE.putFloatVolatile(base, offset, ((Number) value).floatValue());
        else if (t == double.class) UNSAFE.putDoubleVolatile(base, offset, ((Number) value).doubleValue());
        else if (t == short.class) UNSAFE.putShortVolatile(base, offset, ((Number) value).shortValue());
        else if (t == byte.class) UNSAFE.putByteVolatile(base, offset, ((Number) value).byteValue());
        else if (t == char.class) UNSAFE.putCharVolatile(base, offset, (Character) value);
        else UNSAFE.putObjectVolatile(base, offset, value);
        return true;
    }

    private static boolean isStaticOk(Field field, Object target) {
        return Modifier.isStatic(field.getModifiers()) || target != null;
    }

    /**
     * {@code setAccessible(true)} that tolerates the module system's refusal (private fields of JDK classes, which
     * legacy mods reflected into freely on Java 8): reads and writes of such fields then go through Unsafe.
     */
    /** Layout twin of AccessibleObject's first field, to find where {@code override} lives (the field itself is hidden). */
    @SuppressWarnings("unused")
    private static final class OverrideProbe {
        boolean override;
    }

    public static void setAccessible(java.lang.reflect.AccessibleObject object, boolean flag) {
        // a null here is the mod's own bug (a failed lookup); the forced write below would crash the JVM on it
        if (object == null) throw new NullPointerException("Cannot invoke \"java.lang.reflect.AccessibleObject.setAccessible(boolean)\" because the reflected member is null");
        try {
            object.setAccessible(flag);
        } catch (RuntimeException e) {
            // InaccessibleObjectException (a JDK member in a module that is not opened to the mod): the legacy mod ran
            // on a JVM with no such protection, so force the override flag. Fields also have the get/set fallbacks.
            if (flag) {
                try {
                    UNSAFE.putBoolean(object, UNSAFE.objectFieldOffset(OverrideProbe.class.getDeclaredField("override")), true);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // stays inaccessible
                }
            }
        }
    }

    public static void setAccessible(java.lang.reflect.Method method, boolean flag) {
        setAccessible((java.lang.reflect.AccessibleObject) method, flag);
    }

    public static void setAccessible(java.lang.reflect.Constructor<?> constructor, boolean flag) {
        setAccessible((java.lang.reflect.AccessibleObject) constructor, flag);
    }

    public static void setAccessible(Field field, boolean flag) {
        setAccessible((java.lang.reflect.AccessibleObject) field, flag);
    }

    /**
     * The shim declares fields legacy code only knows as virtual ones (reads are redirected to {@code mcc$get$<name>}); reflection
     * on such a field must go the same way, or it sees the empty phantom (mods' own reflection helpers for {@code NBTTagList.tagList}).
     */
    private static final java.util.Map<Field, java.lang.reflect.Method[]> VIRTUAL = new java.util.concurrent.ConcurrentHashMap<>();

    private static java.lang.reflect.Method virtualAccessor(Field field, boolean write) {
        if (!field.getDeclaringClass().getName().startsWith("legacyconnector.")) return null;
        java.lang.reflect.Method m = VIRTUAL.computeIfAbsent(field, f -> {
            java.lang.reflect.Method[] found = new java.lang.reflect.Method[2];
            int base = Modifier.isStatic(f.getModifiers()) ? 0 : 1;
            for (java.lang.reflect.Method candidate : f.getDeclaringClass().getDeclaredMethods()) {
                if (!Modifier.isStatic(candidate.getModifiers())) continue;
                if (candidate.getName().equals("mcc$get$" + f.getName()) && candidate.getParameterCount() == base) found[0] = candidate;
                else if (candidate.getName().equals("mcc$set$" + f.getName()) && candidate.getParameterCount() == base + 1) found[1] = candidate;
            }
            return found;
        })[write ? 1 : 0];
        return m;
    }

    private static Object invokeVirtual(java.lang.reflect.Method accessor, Field field, Object target, Object... value) {
        Object[] args = Modifier.isStatic(field.getModifiers()) ? value
                : value.length == 0 ? new Object[] {target} : new Object[] {target, value[0]};
        try {
            accessor.setAccessible(true);
            return accessor.invoke(null, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("virtual field accessor " + accessor, e);
        }
    }

    public static Object get(Field field, Object target) throws IllegalAccessException {
        java.lang.reflect.Method getter = virtualAccessor(field, false);
        if (getter != null) return invokeVirtual(getter, field, target);
        if (target instanceof FieldSync sync) sync.mcc$beforeFieldRead(field);
        try {
            return field.get(target);
        } catch (IllegalAccessException e) {
            if (!isStaticOk(field, target)) throw e;
            return unsafeGet(field, target);
        }
    }

    public static int getInt(Field field, Object target) throws IllegalAccessException {
        return ((Number) get(field, target)).intValue();
    }

    public static long getLong(Field field, Object target) throws IllegalAccessException {
        return ((Number) get(field, target)).longValue();
    }

    public static boolean getBoolean(Field field, Object target) throws IllegalAccessException {
        return (Boolean) get(field, target);
    }

    public static float getFloat(Field field, Object target) throws IllegalAccessException {
        return ((Number) get(field, target)).floatValue();
    }

    public static double getDouble(Field field, Object target) throws IllegalAccessException {
        return ((Number) get(field, target)).doubleValue();
    }

    private static Object unsafeGet(Field field, Object target) {
        boolean isStatic = Modifier.isStatic(field.getModifiers());
        Object base = isStatic ? UNSAFE.staticFieldBase(field) : target;
        long offset = isStatic ? UNSAFE.staticFieldOffset(field) : UNSAFE.objectFieldOffset(field);
        Class<?> t = field.getType();
        if (t == int.class) return UNSAFE.getIntVolatile(base, offset);
        if (t == long.class) return UNSAFE.getLongVolatile(base, offset);
        if (t == boolean.class) return UNSAFE.getBooleanVolatile(base, offset);
        if (t == float.class) return UNSAFE.getFloatVolatile(base, offset);
        if (t == double.class) return UNSAFE.getDoubleVolatile(base, offset);
        if (t == short.class) return UNSAFE.getShortVolatile(base, offset);
        if (t == byte.class) return UNSAFE.getByteVolatile(base, offset);
        if (t == char.class) return UNSAFE.getCharVolatile(base, offset);
        return UNSAFE.getObjectVolatile(base, offset);
    }
}
