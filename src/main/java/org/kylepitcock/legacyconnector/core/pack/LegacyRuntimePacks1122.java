package org.kylepitcock.legacyconnector.core.pack;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Serves runtime resource packs registered by 1.12 mods through the normal modern resource stack. */
public final class LegacyRuntimePacks1122 extends AbstractPackResources {
    private LegacyRuntimePacks1122(PackLocationInfo location) { super(location); }

    static void onAddPackFinders(AddPackFindersEvent event) {
        PackLocationInfo info = new PackLocationInfo("legacyconnector_runtime_packs_1122", Component.literal("Legacy 1.12 runtime packs"), PackSource.BUILT_IN, Optional.empty());
        Pack.ResourcesSupplier supplier = new Pack.ResourcesSupplier() {
            @Override public PackResources openPrimary(PackLocationInfo location) { return new LegacyRuntimePacks1122(location); }
            @Override public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) { return new LegacyRuntimePacks1122(location); }
        };
        Pack pack = Pack.readMetaAndCreate(info, supplier, PackType.CLIENT_RESOURCES, new PackSelectionConfig(true, Pack.Position.TOP, false));
        if (pack != null) event.addRepositorySource(consumer -> consumer.accept(pack));
    }

    @Override public IoSupplier<InputStream> getRootResource(String... elements) {
        if (elements.length != 1 || !elements[0].equals("pack.mcmeta")) return null;
        int format = SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES);
        byte[] bytes = ("{\"pack\":{\"pack_format\":" + format + ",\"description\":\"Legacy runtime packs\"}}").getBytes(StandardCharsets.UTF_8);
        return () -> new ByteArrayInputStream(bytes);
    }

    @Override public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
        if (type != PackType.CLIENT_RESOURCES) return null;
        var legacy = new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(location.getNamespace(), location.getPath());
        try (InputStream in = legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft().mcc$runtimeExtraPackStream(legacy)) {
            if (in == null) return null;
        } catch (IOException | RuntimeException | LinkageError e) { return null; }
        return () -> {
            InputStream in = legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft().mcc$runtimeExtraPackStream(legacy);
            if (in == null) throw new java.io.FileNotFoundException(location.toString());
            return in;
        };
    }

    @Override public Set<String> getNamespaces(PackType type) {
        Set<String> result = new HashSet<>();
        if (type == PackType.CLIENT_RESOURCES) {
            try {
                for (String domain : legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft().mcc$runtimeExtraPackDomains())
                    if (ResourceLocation.isValidNamespace(domain)) result.add(domain);
            } catch (RuntimeException | LinkageError ignored) { }
        }
        return result;
    }

    // The 1.12 IResourcePack interface has no listing operation; named lookups still work.
    @Override public void listResources(PackType type, String namespace, String path, ResourceOutput output) { }
    @Override public void close() { }
}
