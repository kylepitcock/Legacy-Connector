package org.kylepitcock.legacyconnector.compat.thaumcraft;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.extensibility.*;
import org.objectweb.asm.tree.ClassNode;

class ThaumcraftFixMixinEvidenceTest {
    static final class Config implements IMixinConfig {
        final String name;
        String owner = "owner";
        boolean prepared = true;
        String mixinPackage = "example.mixin.";
        List<String> mixinClasses = List.of("Common");
        List<String> mixinClassesClient = List.of("ClientOnly");
        List<String> mixinClassesServer = List.of();
        List<IMixinInfo> mixins = List.of(new Mixin("example.mixin.Common"), new Mixin("example.mixin.ClientOnly"));
        IMixinConfigPlugin plugin;
        Config(String name) { this.name = name; }
        public MixinEnvironment getEnvironment() { return null; }
        public String getName() { return name; }
        public IMixinConfigSource getSource() { return new IMixinConfigSource() { public String getId() { return owner; } public String getDescription() { return owner; } }; }
        public String getCleanSourceId() { return owner; }
        public String getMixinPackage() { return mixinPackage; }
        public int getPriority() { return 1000; }
        public IMixinConfigPlugin getPlugin() { return plugin; }
        public boolean isRequired() { return false; }
        public Set<String> getTargets() { return Set.of(); }
        public <V> void decorate(String key, V value) {}
        public boolean hasDecoration(String key) { return org.spongepowered.asm.mixin.FabricUtil.KEY_MOD_ID.equals(key); }
        @SuppressWarnings("unchecked") public <V> V getDecoration(String key) { return (V) owner; }
    }
    static final class Mixin implements IMixinInfo {
        final String name; Object state = new Object(); Object pendingState;
        Mixin(String name) { this.name = name; }
        public IMixinConfig getConfig() { return null; }
        public String getName() { return name; }
        public String getClassName() { return name; }
        public String getClassRef() { return name; }
        public byte[] getClassBytes() { return new byte[0]; }
        public boolean isDetachedSuper() { return false; }
        public ClassNode getClassNode(int flags) { return null; }
        public List<String> getTargetClasses() { return List.of(); }
        public int getPriority() { return 0; }
        public MixinEnvironment.Phase getPhase() { return null; }
    }
    @Test void requiresEveryOriginalConfigWithExactOwnerAndPreparedStaticMixins() throws Exception {
        Map<String,String> requests = new LinkedHashMap<>();
        for (String original : ThaumcraftFixMixinEvidence.ORIGINAL_CONFIGS) requests.put(original, "converted." + original);
        Map<String, Set<String>> original = new HashMap<>();
        for (String name : requests.keySet()) original.put(name, Set.of("example.mixin.Common", "example.mixin.ClientOnly"));
        var configs = new ArrayList<Config>();
        for (String name : requests.values()) configs.add(new Config(name));
        assertTrue(ThaumcraftFixMixinEvidence.verify(requests,"owner",MixinEnvironment.Side.CLIENT,configs,original));
        original.put("mixin/aura.json", Set.of("example.mixin.Missing"));
        assertFalse(ThaumcraftFixMixinEvidence.verify(requests,"owner",MixinEnvironment.Side.CLIENT,configs,original));
        original.put("mixin/aura.json", Set.of("example.mixin.Common", "example.mixin.ClientOnly"));
        configs.getFirst().owner = "different";
        assertFalse(ThaumcraftFixMixinEvidence.verify(requests,"owner",MixinEnvironment.Side.CLIENT,configs,original));
        configs.getFirst().owner = "owner"; configs.getFirst().prepared = false;
        assertFalse(ThaumcraftFixMixinEvidence.verify(requests,"owner",MixinEnvironment.Side.CLIENT,configs,original));
        configs.getFirst().prepared = true; configs.getFirst().mixins = List.of(new Mixin("example.mixin.Common"));
        assertFalse(ThaumcraftFixMixinEvidence.verify(requests,"owner",MixinEnvironment.Side.CLIENT,configs,original));
        for (String name : requests.keySet()) original.put(name, Set.of("example.mixin.Common"));
        for (Config config : configs) config.mixins = List.of(new Mixin("example.mixin.Common"));
        assertTrue(ThaumcraftFixMixinEvidence.verify(requests,"owner",MixinEnvironment.Side.SERVER,configs,original));
        assertFalse(ThaumcraftFixMixinEvidence.verify(requests,"owner",MixinEnvironment.Side.UNKNOWN,configs,original));
        configs.removeFirst();
        assertFalse(ThaumcraftFixMixinEvidence.verify(requests,"owner",MixinEnvironment.Side.CLIENT,configs,original));
    }
    @Test void rejectsMissingOriginalAndAliasedConfigs() throws Exception {
        Map<String,String> requests = new HashMap<>();
        for (String original : ThaumcraftFixMixinEvidence.ORIGINAL_CONFIGS) requests.put(original, "same");
        assertFalse(ThaumcraftFixMixinEvidence.verify(requests,"owner",MixinEnvironment.Side.SERVER,List.of(),Map.of()));
        requests.remove("mixin/aura.json");
        assertFalse(ThaumcraftFixMixinEvidence.verify(requests,"owner",MixinEnvironment.Side.SERVER,List.of(),Map.of()));
    }
    @Test void readsEachOriginalConfigAndRejectsUnknownPlugins() throws Exception {
        var jar = java.nio.file.Files.createTempFile("thaumcraft-evidence", ".jar");
        try {
            try (var zip = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(jar))) {
                for (String name : ThaumcraftFixMixinEvidence.ORIGINAL_CONFIGS) {
                    zip.putNextEntry(new java.util.zip.ZipEntry(name));
                    zip.write("{\"package\":\"example.mixin\",\"mixins\":[\"Common\"],\"client\":[\"ClientOnly\"]}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
            }
            var client = ThaumcraftFixMixinEvidence.readOriginal(jar, MixinEnvironment.Side.CLIENT);
            var server = ThaumcraftFixMixinEvidence.readOriginal(jar, MixinEnvironment.Side.SERVER);
            assertEquals(Set.of("example.mixin.Common", "example.mixin.ClientOnly"), client.get("mixin/aura.json"));
            assertEquals(Set.of("example.mixin.Common"), server.get("mixin/aura.json"));
            try (var zip = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(jar))) {
                for (String name : ThaumcraftFixMixinEvidence.ORIGINAL_CONFIGS) {
                    zip.putNextEntry(new java.util.zip.ZipEntry(name));
                    zip.write("{\"package\":\"example.mixin\",\"plugin\":\"unknown.Plugin\",\"mixins\":[]}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
            }
            assertThrows(java.io.IOException.class, () -> ThaumcraftFixMixinEvidence.readOriginal(jar, MixinEnvironment.Side.CLIENT));
        } finally { java.nio.file.Files.deleteIfExists(jar); }
    }

}
