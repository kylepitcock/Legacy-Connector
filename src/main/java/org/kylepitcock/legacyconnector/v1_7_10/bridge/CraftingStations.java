package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Legacy blocks that craft vanilla crafting-table recipes (an automatic or advanced workbench): their tile entity looks recipes up in the
 * crafting manager ({@code CraftingManager.findMatchingRecipe}, or walks {@code getRecipeList()} testing {@code IRecipe.matches}), itself or
 * through a static helper of the mod that does ({@code CraftingHelper.findMatchingRecipe} of BuildCraft 3.4.6). JEI lists
 * such blocks as catalysts of the crafting category, so a station's "uses" show every crafting recipe, as a crafting table's do. Found from
 * the bytecode (block -> the tile classes it creates -> their crafting lookups), then confirmed per subtype by creating the subtype's tile
 * entity (a block holding several machines creates a different tile per metadata). A manual workbench keeps the lookup in its container
 * instead (RedPower's Project Table): a tile whose container looks recipes up and has a crafting result slot is a station too.
 */
public final class CraftingStations {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/CraftingStations");
    private static final Map<String, Boolean> CRAFTS = new HashMap<>();
    private static final Map<String, Set<String>> LOOKUPS = new HashMap<>();
    private static List<net.minecraft.world.item.ItemStack> stations;

    private CraftingStations() {}

    /** The modern stacks of the legacy crafting stations among the given legacy stacks (NEI's item list: every item and subtype). */
    public static synchronized List<net.minecraft.world.item.ItemStack> find(List<ItemStack> items) {
        if (stations != null) return stations;
        List<net.minecraft.world.item.ItemStack> out = new ArrayList<>();
        Map<Class<?>, Set<String>> createdByBlock = new HashMap<>();
        List<String> unconfirmed = new ArrayList<>();
        int listed = 0;
        int candidates = 0;
        int noItem = 0;
        int noBlock = 0;
        List<String> scanned = new ArrayList<>();
        if (items != null) {
            for (ItemStack s : items) {
                try {
                    if (s == null || !(s.getItem() instanceof ItemBlock ib)) {
                        noItem++;
                        continue;
                    }
                    Block block = ib.mcc$block();
                    if (block == null) {
                        noBlock++;
                        continue;
                    }
                    listed++;
                    Set<String> created = createdByBlock.computeIfAbsent(block.getClass(), CraftingStations::createdClasses);
                    boolean candidate = false;
                    for (String c : created) {
                        if (crafts(c, block.getClass().getClassLoader())) {
                            candidate = true;
                            break;
                        }
                    }
                    if (!candidate) continue;
                    candidates++;
                    TileEntity te = null;
                    String why = null;
                    try {
                        int meta = ib.getMetadata(s.getItemDamage());
                        if (block.hasTileEntity(meta)) te = block.createTileEntity(null, meta);
                        if (te == null) why = "no tile entity for metadata " + meta;
                    } catch (RuntimeException | LinkageError e) {
                        why = e.toString();
                    }
                    if (te == null) {
                        // the tile cannot be asked: a block that is one machine (no subtypes) and builds a crafting tile is that station
                        unconfirmed.add(block.getClass().getName() + ": " + why);
                        if (s.getItem().getHasSubtypes()) continue;
                    } else if (!crafts(te.getClass().getName(), te.getClass().getClassLoader())) {
                        continue;
                    }
                    net.minecraft.world.item.ItemStack modern = s.mcc$modern();
                    if (!modern.isEmpty()) out.add(modern.copyWithCount(1));
                } catch (RuntimeException | LinkageError e) {
                    unconfirmed.add(s.getItem().getClass().getName() + ": " + e);
                }
            }
        }
        if (out.isEmpty() && listed > 0) askTiles(items, out);
        if (listed > 0) addContainerStations(items, out);
        if (out.isEmpty() || LOG.isDebugEnabled()) {
            // diagnostic: why nothing (or what) was found
            for (Map.Entry<Class<?>, Set<String>> e : createdByBlock.entrySet()) {
                for (String c : e.getValue()) {
                    if (CRAFTS.getOrDefault(c, false)) scanned.add(e.getKey().getName() + " creates " + c);
                }
            }
            // by simple names: package names such as "minecraft" or "buildcraft" say nothing
            List<String> likely = new ArrayList<>();
            for (Map.Entry<Class<?>, Set<String>> e : createdByBlock.entrySet()) {
                StringBuilder created = new StringBuilder();
                for (String c : e.getValue()) {
                    if (workbenchName(c)) created.append(' ').append(c).append('=').append(CRAFTS.get(c));
                }
                if (likely.size() < 40 && (!created.isEmpty() || workbenchName(e.getKey().getName()))) likely.add(e.getKey().getName() + " creates" + created);
            }
            LOG.info("Crafting station scan: {} class file(s) read from mod files, {} verdict(s); workbench-like blocks: {}", fromModFiles, CRAFTS.size(), likely);
            LOG.info("Crafting station scan: {} stacks, {} not block items, {} block items without a block, {} listed, {} candidate(s), {} block class(es) scanned, crafting tile classes: {}",
                    items == null ? -1 : items.size(), noItem, noBlock, listed, candidates, createdByBlock.size(), scanned);
        }
        LOG.info("{} legacy crafting station(s) are catalysts of the crafting recipes ({} block items looked at): {}", out.size(), listed, out);
        if (!unconfirmed.isEmpty()) LOG.info("Crafting station candidates whose tile entity could not be asked: {}", unconfirmed);
        // an empty item list is not an answer: ask again once it is filled
        if (listed > 0) stations = out;
        return out;
    }

    private static boolean workbenchName(String className) {
        String n = className.substring(className.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.ROOT);
        return n.contains("workbench") || n.contains("crafting") || n.contains("autocraft");
    }

    /**
     * Second way when the blocks' bytecode named no station: every block item's tile entity is created and asked. It does not depend on how
     * the block builds its tile (a client found none among the blocks a server finds two in).
     */
    private static void askTiles(List<ItemStack> items, List<net.minecraft.world.item.ItemStack> out) {
        Set<String> asked = new LinkedHashSet<>();
        for (ItemStack s : items) {
            try {
                if (s == null || !(s.getItem() instanceof ItemBlock ib) || ib.mcc$block() == null) continue;
                Block block = ib.mcc$block();
                int meta = ib.getMetadata(s.getItemDamage());
                if (!block.hasTileEntity(meta)) continue;
                TileEntity te = block.createTileEntity(null, meta);
                if (te == null) continue;
                boolean crafts = crafts(te.getClass().getName(), te.getClass().getClassLoader());
                if (workbenchName(te.getClass().getName())) asked.add(te.getClass().getName() + "=" + crafts);
                if (!crafts) continue;
                net.minecraft.world.item.ItemStack modern = s.mcc$modern();
                if (!modern.isEmpty()) out.add(modern.copyWithCount(1));
            } catch (RuntimeException | LinkageError e) {
                // a block that needs a world to build its tile entity
            }
        }
        LOG.info("Crafting station scan by tile entities: {} station(s); workbench-like tiles: {}", out.size(), asked);
    }

    /** The blocks whose tile entity is crafted at through a container that does the lookup itself. */
    private static void addContainerStations(List<ItemStack> items, List<net.minecraft.world.item.ItemStack> out) {
        Map<Class<?>, Boolean> served = new HashMap<>();
        for (ItemStack s : items) {
            try {
                if (s == null || !(s.getItem() instanceof ItemBlock ib) || ib.mcc$block() == null) continue;
                Block block = ib.mcc$block();
                int meta = ib.getMetadata(s.getItemDamage());
                if (!block.hasTileEntity(meta)) continue;
                TileEntity te = block.createTileEntity(null, meta);
                if (te == null || !served.computeIfAbsent(te.getClass(), CraftingStations::hasCraftingContainer)) continue;
                net.minecraft.world.item.ItemStack modern = s.mcc$modern();
                if (modern.isEmpty() || out.stream().anyMatch(o -> net.minecraft.world.item.ItemStack.isSameItemSameComponents(o, modern))) continue;
                out.add(modern.copyWithCount(1));
            } catch (RuntimeException | LinkageError e) {
                // a block that needs a world to build its tile entity
            }
        }
    }

    /** Class names by package, over all mod files. */
    private static final Map<String, List<String>> PACKAGES = new HashMap<>();

    private static List<String> classesIn(String pkg) {
        return PACKAGES.computeIfAbsent(pkg, p -> {
            List<String> out = new ArrayList<>();
            try {
                for (var info : net.neoforged.fml.ModList.get().getModFiles()) {
                    java.nio.file.Path dir = info.getFile().findResource(p.replace('.', '/'));
                    if (!java.nio.file.Files.isDirectory(dir)) continue;
                    try (var files = java.nio.file.Files.list(dir)) {
                        files.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".class"))
                                .forEach(n -> out.add(p + "." + n.substring(0, n.length() - 6)));
                    }
                }
            } catch (Exception | LinkageError e) {
                // outside a running game: no list
            }
            return out;
        });
    }

    /**
     * Whether a class beside the tile entity is a crafting container for it: its constructor takes the tile, it looks crafting recipes up
     * and it makes a crafting result slot (a pattern encoder that only previews the result has none).
     */
    private static boolean hasCraftingContainer(Class<?> tile) {
        String name = tile.getName();
        if (isShim(name) || name.lastIndexOf('.') < 0) return false;
        String parameter = "L" + name.replace('.', '/') + ";";
        ClassLoader loader = tile.getClassLoader();
        for (String candidate : classesIn(name.substring(0, name.lastIndexOf('.')))) {
            byte[] bytes = bytes(candidate, loader);
            if (bytes == null) continue;
            Scan scan = scan(bytes);
            if (!scan.crafts() || scan.constructors.stream().noneMatch(d -> d.contains(parameter))) continue;
            for (String made : scan.created) {
                if (isCraftingSlot(made, loader)) return true;
            }
        }
        return false;
    }

    private static boolean isCraftingSlot(String name, ClassLoader loader) {
        for (int depth = 0; name != null && depth < 8; depth++) {
            if (name.endsWith(".inventory.SlotCrafting")) return true;
            if (isShim(name)) return false;
            byte[] bytes = bytes(name, loader);
            name = bytes == null ? null : scan(bytes).superName;
        }
        return false;
    }

    /** The classes a block's class (and its superclasses below the shim) instantiate: its tile entities among them. */
    private static Set<String> createdClasses(Class<?> type) {
        Set<String> out = new LinkedHashSet<>();
        for (Class<?> c = type; c != null && !isShim(c.getName()); c = c.getSuperclass()) {
            byte[] bytes = bytes(c.getName(), c.getClassLoader());
            if (bytes == null) continue;
            new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitTypeInsn(int opcode, String t) {
                            if (opcode == Opcodes.NEW) out.add(t.replace('/', '.'));
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return out;
    }

    /** Whether a tile entity class (with its superclasses below the shim and its nested classes) looks recipes up in the crafting manager. */
    static synchronized boolean crafts(String name, ClassLoader loader) {
        Boolean known = CRAFTS.get(name);
        if (known != null) return known;
        CRAFTS.put(name, false); // cycles (nested <-> outer) end here
        boolean result = false;
        String current = name;
        for (int depth = 0; current != null && !isShim(current) && depth < 12 && !result; depth++) {
            byte[] bytes = bytes(current, loader);
            if (bytes == null) break;
            Scan scan = scan(bytes);
            result = scan.crafts();
            for (Call call : scan.staticCalls) {
                if (result) break;
                if (!isShim(call.owner())) result = looksUpRecipes(call, loader);
            }
            for (String nested : scan.nested) {
                if (result) break;
                if (nested.startsWith(current + "$")) result = crafts(nested, loader);
            }
            current = scan.superName;
        }
        CRAFTS.put(name, result);
        return result;
    }

    /** Whether the called static method itself does the crafting lookup. */
    private static boolean looksUpRecipes(Call call, ClassLoader loader) {
        Set<String> lookups = LOOKUPS.get(call.owner());
        if (lookups == null) {
            byte[] bytes = bytes(call.owner(), loader);
            lookups = bytes == null ? Set.of() : scan(bytes).lookupMethods;
            LOOKUPS.put(call.owner(), lookups);
        }
        return lookups.contains(call.method());
    }

    private static boolean isShim(String name) {
        return name.startsWith("legacyconnector.") || name.startsWith("java.") || name.startsWith("net.minecraft.") || name.startsWith("org.kylepitcock.");
    }

    /** A static method call: the owner's class name, and the method's name and descriptor. */
    private record Call(String owner, String method) {}

    private static final class Scan {
        final Set<Call> staticCalls = new LinkedHashSet<>();
        /** The methods (name and descriptor) of the class that do the lookup within their own code. */
        final Set<String> lookupMethods = new java.util.HashSet<>();
        boolean findMatching;
        boolean recipeList;
        boolean matches;
        String superName;
        final List<String> nested = new ArrayList<>();
        final List<String> constructors = new ArrayList<>();
        final Set<String> created = new LinkedHashSet<>();

        boolean crafts() {
            return findMatching || recipeList && matches;
        }
    }

    static Scan scan(byte[] bytes) {
        Scan scan = new Scan();
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                scan.superName = superName == null ? null : superName.replace('/', '.');
            }

            @Override
            public void visitInnerClass(String name, String outerName, String innerName, int access) {
                scan.nested.add(name.replace('/', '.'));
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                String self = name + descriptor;
                if (name.equals("<init>")) scan.constructors.add(descriptor);
                return new MethodVisitor(Opcodes.ASM9) {
                    private boolean recipeList;
                    private boolean matches;

                    @Override
                    public void visitTypeInsn(int opcode, String type) {
                        if (opcode == Opcodes.NEW) scan.created.add(type.replace('/', '.'));
                    }

                    @Override
                    public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean itf) {
                        if (owner.endsWith("/item/crafting/CraftingManager")) {
                            if (method.equals("findMatchingRecipe")) {
                                scan.findMatching = true;
                                scan.lookupMethods.add(self);
                            } else if (method.equals("getRecipeList")) {
                                scan.recipeList = recipeList = true;
                            }
                        } else if (owner.endsWith("/item/crafting/IRecipe") && method.equals("matches")) {
                            scan.matches = matches = true;
                        } else if (opcode == Opcodes.INVOKESTATIC) {
                            scan.staticCalls.add(new Call(owner.replace('/', '.'), method + desc));
                        }
                        if (recipeList && matches) scan.lookupMethods.add(self);
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return scan;
    }

    private static int missingBytes;
    private static int fromModFiles;

    private static byte[] modFileBytes(String path) {
        try {
            for (var info : net.neoforged.fml.ModList.get().getModFiles()) {
                java.nio.file.Path p = info.getFile().findResource(path);
                if (java.nio.file.Files.isRegularFile(p)) {
                    fromModFiles++;
                    return java.nio.file.Files.readAllBytes(p);
                }
            }
        } catch (Exception | LinkageError e) {
            // outside a running game (unit tests): the class loaders
        }
        return null;
    }

    private static byte[] bytes(String name, ClassLoader loader) {
        String path = name.replace('.', '/') + ".class";
        // the mod file that holds the class is the translated jar: ask it first, class loaders may answer with other bytes or none
        byte[] own = modFileBytes(path);
        if (own != null) return own;
        Class<?> type = null;
        try {
            type = Class.forName(name, false, loader);
            try (InputStream in = type.getModule().getResourceAsStream(path)) {
                if (in != null) return in.readAllBytes();
            }
        } catch (Exception | LinkageError e) {
            // try the loaders
        }
        List<ClassLoader> loaders = new ArrayList<>();
        if (loader != null) loaders.add(loader);
        if (type != null && type.getClassLoader() != null) loaders.add(type.getClassLoader());
        if (Thread.currentThread().getContextClassLoader() != null) loaders.add(Thread.currentThread().getContextClassLoader());
        for (ClassLoader l : loaders) {
            try (InputStream in = l.getResourceAsStream(path)) {
                if (in != null) return in.readAllBytes();
            } catch (Exception e) {
                // next
            }
        }
        // the code source (the translated jar): a module or loader may hide its own class files from resource lookups
        try {
            if (type != null && type.getProtectionDomain().getCodeSource() != null) {
                java.net.URL loc = type.getProtectionDomain().getCodeSource().getLocation();
                try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(new java.io.File(loc.toURI()))) {
                    java.util.zip.ZipEntry e = zip.getEntry(path);
                    if (e != null) try (InputStream in = zip.getInputStream(e)) { return in.readAllBytes(); }
                }
            }
        } catch (Exception | LinkageError e) {
            // give up
        }
        if (missingBytes++ < 5) LOG.info("Crafting station scan: no class bytes for {} (loader {})", name, loader);
        return null;
    }
}
