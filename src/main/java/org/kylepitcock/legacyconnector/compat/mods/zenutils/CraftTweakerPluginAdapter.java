package org.kylepitcock.legacyconnector.compat.mods.zenutils;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Runs only the original audited parser-plugin callbacks on isolated class-node copies. */
public final class CraftTweakerPluginAdapter implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/ZenPlugin");
    private static final String ORIGINAL = "youyihj.zenutils.impl.mixin.crafttweaker.CraftTweakerMixinPlugin";
    private static final String ORIGINAL_ENTRY = ORIGINAL.replace('.', '/') + ".class";
    private static final String ZEN_HASH = "ebf05491a5b819965c78df6cb21e7be9bf6482bbeb8cbb7166db2c5e3464d20d";
    private static final String CT_HASH = "2cd1c68628b78ff5b58a12c94c0dbed8e91d322836bf2d34c9156fee60390e53";
    private static final String PARSER = "stanhebben.zenscript.parser.expression.ParsedExpression";
    private static final String TOKENIZER = "youyihj.zenutils.impl.zenscript.TemplateStringTokener";
    private IMixinConfigPlugin delegate;

    @Override public void onLoad(String mixinPackage) {
        try {
            Path mods = net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("mods");
            byte[] plugin = null;
            boolean ctFound = false;
            for (Path dir : List.of(mods, mods.resolve("1.12.2"))) {
                if (!Files.isDirectory(dir)) continue;
                try (var files = Files.list(dir)) {
                    for (Path file : files.filter(Files::isRegularFile).filter(p -> p.getFileName().toString().endsWith(".jar")).toList()) {
                        try (ZipFile jar = new ZipFile(file.toFile())) {
                            var pluginEntry = jar.getEntry(ORIGINAL_ENTRY);
                            if (pluginEntry != null && ZEN_HASH.equals(hash(file))) {
                                try (InputStream in = jar.getInputStream(pluginEntry)) { plugin = in.readAllBytes(); }
                            }
                            if (jar.getEntry("stanhebben/zenscript/parser/expression/ParsedExpression.class") != null
                                    && CT_HASH.equals(hash(file))) ctFound = true;
                        } catch (java.io.IOException ignored) { /* not a readable candidate */ }
                    }
                }
            }
            if (plugin == null || !ctFound) { LOG.warn("Audited parser plugin or target jar absent; script extensions are unavailable"); return; }
            final byte[] bytes = plugin;
            ClassLoader loader = new ClassLoader(CraftTweakerPluginAdapter.class.getClassLoader()) {
                @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                    if (!ORIGINAL.equals(name)) return super.loadClass(name, resolve);
                    synchronized (getClassLoadingLock(name)) {
                        Class<?> type = findLoadedClass(name);
                        if (type == null) type = defineClass(name, bytes, 0, bytes.length);
                        if (resolve) resolveClass(type);
                        return type;
                    }
                }
            };
            delegate = (IMixinConfigPlugin) loader.loadClass(ORIGINAL).getDeclaredConstructor().newInstance();
        } catch (Exception | LinkageError e) {
            LOG.warn("Cannot load the audited original parser plugin; script extensions are unavailable", e);
        }
    }

    private static String hash(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(path)) {
            byte[] buffer = new byte[16384];
            for (int n; (n = in.read(buffer)) != -1;) digest.update(buffer, 0, n);
        }
        return HexFormat.of().formatHex(digest.digest());
    }
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }

    @Override public void preApply(String targetName, ClassNode target, String mixinName, IMixinInfo info) {
        if (delegate == null) return;
        boolean parser = PARSER.equals(targetName) && mixinName.endsWith(".MixinParsedExpression");
        boolean tokenizer = TOKENIZER.equals(targetName) && mixinName.endsWith(".MixinTemplateStringTokener");
        if (!parser && !tokenizer) return;
        try {
            // Capture node identity before the original, deterministic plugin edits an isolated copy.
            ClassNode trial = new ClassNode();
            target.accept(trial);
            if (target.methods.size() != trial.methods.size() || target.fields.size() != trial.fields.size()) throw new IllegalStateException("class structure changed while copying");
            Map<AbstractInsnNode, AbstractInsnNode> original = new IdentityHashMap<>();
            for (int i = 0; i < target.methods.size(); i++) {
                MethodNode actual = target.methods.get(i), copy = trial.methods.get(i);
                if (!actual.name.equals(copy.name) || !actual.desc.equals(copy.desc)) throw new IllegalStateException("method order changed");
                AbstractInsnNode[] a = actual.instructions.toArray(), b = copy.instructions.toArray();
                if (a.length != b.length) throw new IllegalStateException("instruction copy mismatch");
                for (int j = 0; j < a.length; j++) original.put(b[j], a[j]);
            }
            if (parser && countTemplateCalls(target) != 0) return; // callback has already run
            List<Integer> originalKeys = parser ? primarySwitchKeys(target) : null;
            if (parser && !originalKeys.equals(List.of(1, 2, 3, 4, 5, 7, 30, 35, 108, 140, 141, 142)))
                throw new IllegalStateException("unexpected original parser switch");
            delegate.preApply(targetName, trial, mixinName, null);
            if (target.methods.size() != trial.methods.size() || target.fields.size() != trial.fields.size()) throw new IllegalStateException("plugin changed class schema");
            if (parser && countTemplateCalls(trial) != 1) throw new IllegalStateException("original plugin did not install exactly one template branch");
            if (parser) {
                List<Integer> expected = new ArrayList<>(originalKeys);
                expected.add(196);
                if (!expected.equals(primarySwitchKeys(trial))) throw new IllegalStateException("unexpected template switch delta");
            }
            if (tokenizer && (countConstructorFields(target) != 0 || countConstructorFields(trial) != 2))
                throw new IllegalStateException("unexpected tokenizer constructor changes");
            List<Plan> plans = new ArrayList<>();
            Set<String> allowed = parser ? Set.of("readPrimaryExpression", "readPostfixExpression") : Set.of("<init>");
            for (int i = 0; i < target.methods.size(); i++) {
                MethodNode actual = target.methods.get(i), copy = trial.methods.get(i);
                Plan plan = new Plan(actual, copy, original);
                if (plan.changed && !allowed.contains(actual.name)) throw new IllegalStateException("unexpected method edit " + actual.name);
                if (plan.changed) plans.add(plan);
            }
            if (plans.isEmpty()) throw new IllegalStateException("original plugin produced no replayable edit");
            for (int i = 0; i < target.fields.size(); i++) {
                var a = target.fields.get(i); var b = trial.fields.get(i);
                if (!a.name.equals(b.name) || !a.desc.equals(b.desc)) throw new IllegalStateException("field schema changed");
                if (a.access != b.access && !(tokenizer && a.name.equals("startPosition") && b.access == (a.access | Opcodes.ACC_FINAL)))
                    throw new IllegalStateException("unexpected field edit " + a.name);
            }
            // Analyze the in-memory clone. Serializing pre-Mixin stack-map frames here is invalid:
            // Mixin recomputes them after all callbacks and transformations have completed.
            for (var method : trial.methods) if ((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) == 0) {
                method.maxStack += 16;
                new Analyzer<>(new BasicVerifier()).analyze(trial.name, method);
            }
            try {
                for (Plan plan : plans) plan.apply();
                if (tokenizer) for (int i = 0; i < target.fields.size(); i++) target.fields.get(i).access = trial.fields.get(i).access;
            } catch (RuntimeException | LinkageError failure) {
                for (int i = plans.size() - 1; i >= 0; i--) plans.get(i).rollback();
                throw failure;
            }
            LOG.info("Applied verified original parser-plugin callback to {}", targetName);
        } catch (Exception | LinkageError e) {
            LOG.warn("Original parser plugin could not safely prepare {}; callback skipped", targetName, e);
        }
    }

    private static List<Integer> primarySwitchKeys(ClassNode node) {
        List<Integer> found = null;
        for (MethodNode m : node.methods) if (m.name.equals("readPrimaryExpression"))
            for (var i : m.instructions) if (i instanceof LookupSwitchInsnNode sw && sw.keys.contains(1) && sw.keys.contains(142)) {
                if (found != null) throw new IllegalStateException("ambiguous parser switch");
                found = List.copyOf(sw.keys);
            }
        if (found == null) throw new IllegalStateException("parser switch absent");
        return found;
    }

    private static int countTemplateCalls(ClassNode node) {
        int count = 0;
        for (MethodNode m : node.methods) if (m.name.equals("readPrimaryExpression"))
            for (var i : m.instructions) if (i instanceof MethodInsnNode call && call.owner.equals("youyihj/zenutils/impl/zenscript/TemplateString") && call.name.equals("getExpression")) count++;
        return count;
    }
    private static int countConstructorFields(ClassNode node) {
        int count = 0;
        for (MethodNode m : node.methods) if (m.name.equals("<init>")) for (var i : m.instructions)
            if (i instanceof FieldInsnNode f && f.getOpcode() == Opcodes.PUTFIELD && f.owner.equals(node.name)
                    && (f.name.equals("startPosition") || f.name.equals("constructing"))) count++;
        return count;
    }

    /** Insertion-only replay preserves every original instruction, label, MethodNode and InsnList. */
    private static final class Plan {
        final MethodNode actual;
        final List<AbstractInsnNode> instructions = new ArrayList<>();
        final Map<LabelNode, LabelNode> labels = new HashMap<>();
        final Map<AbstractInsnNode, AbstractInsnNode> original;
        final List<Runnable> branchEdits = new ArrayList<>();
        final List<Runnable> branchUndo = new ArrayList<>();
        final List<AbstractInsnNode> inserted = new ArrayList<>();
        int branchesApplied;
        final boolean changed;
        Plan(MethodNode actual, MethodNode trial, Map<AbstractInsnNode, AbstractInsnNode> original) {
            this.actual = actual; this.original = original;
            for (var insn : trial.instructions) if (insn instanceof LabelNode label)
                labels.put(label, original.get(label) instanceof LabelNode old ? old : new LabelNode());
            AbstractInsnNode cursor = actual.instructions.getFirst();
            boolean modified = false;
            for (var insn : trial.instructions) {
                AbstractInsnNode old = original.get(insn);
                if (old != null) {
                    if (old != cursor || old.getOpcode() != insn.getOpcode() || old.getClass() != insn.getClass())
                        throw new IllegalStateException("plugin removed, reordered, or replaced an original instruction");
                    cursor = cursor.getNext();
                    if (insn instanceof JumpInsnNode jump) {
                        JumpInsnNode dest = (JumpInsnNode) old; LabelNode label = labels.get(jump.label);
                        if (label == null) throw new IllegalStateException("unknown jump label");
                        if (dest.label != label) { LabelNode previous = dest.label; branchEdits.add(() -> dest.label = label); branchUndo.add(() -> dest.label = previous); modified = true; }
                    } else if (insn instanceof LookupSwitchInsnNode sw) {
                        LookupSwitchInsnNode dest = (LookupSwitchInsnNode) old;
                        List<Integer> keys = List.copyOf(sw.keys);
                        for (int i = 1; i < keys.size(); i++) if (keys.get(i - 1) >= keys.get(i)) throw new IllegalStateException("unordered switch keys");
                        List<LabelNode> mapped = sw.labels.stream().map(labels::get).toList();
                        LabelNode dflt = labels.get(sw.dflt);
                        if (dflt == null || mapped.contains(null) || keys.size() != mapped.size()) throw new IllegalStateException("bad switch labels");
                        if (!dest.keys.equals(keys) || !dest.labels.equals(mapped) || dest.dflt != dflt) {
                            var priorKeys = dest.keys; var priorLabels = dest.labels; LabelNode priorDefault = dest.dflt;
                            branchEdits.add(() -> { dest.keys = new ArrayList<>(keys); dest.labels = new ArrayList<>(mapped); dest.dflt = dflt; });
                            branchUndo.add(() -> { dest.keys = priorKeys; dest.labels = priorLabels; dest.dflt = priorDefault; }); modified = true;
                        }
                    }
                    instructions.add(old);
                } else {
                    instructions.add(insn.clone(labels)); modified = true;
                }
            }
            if (cursor != null) throw new IllegalStateException("plugin removed trailing instructions");
            changed = modified;
        }
        void apply() {
            for (Runnable edit : branchEdits) { edit.run(); branchesApplied++; }
            AbstractInsnNode cursor = actual.instructions.getFirst();
            for (AbstractInsnNode insn : instructions) {
                if (insn == cursor) { cursor = cursor.getNext(); continue; }
                if (cursor == null) actual.instructions.add(insn); else actual.instructions.insertBefore(cursor, insn);
                inserted.add(insn);
            }
        }
        void rollback() {
            for (int i = inserted.size() - 1; i >= 0; i--) actual.instructions.remove(inserted.get(i));
            inserted.clear();
            while (branchesApplied > 0) branchUndo.get(--branchesApplied).run();
        }
    }
    @Override public void postApply(String targetName, ClassNode target, String mixinName, IMixinInfo info) {}
}
