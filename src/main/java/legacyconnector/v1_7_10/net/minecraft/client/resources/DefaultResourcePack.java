package legacyconnector.v1_7_10.net.minecraft.client.resources;

import java.awt.image.BufferedImage;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import legacyconnector.v1_7_10.net.minecraft.client.resources.data.IMetadataSection;
import legacyconnector.v1_7_10.net.minecraft.client.resources.data.IMetadataSerializer;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;

/**
 * The game's own assets ({@code Minecraft.mcDefaultResourcePack}): mods read vanilla resources from it past the player's resource packs. Served
 * from the modern game's vanilla pack, with 1.7.10 texture paths mapped to their modern files.
 */
public class DefaultResourcePack implements IResourcePack {
    /** The one instance the game holds (not a 1.7.10 member). */
    public static final DefaultResourcePack mcc$INSTANCE = new DefaultResourcePack();

    private static PackResources vanilla() {
        return net.minecraft.client.Minecraft.getInstance().getVanillaPackResources();
    }

    private static net.minecraft.server.packs.resources.IoSupplier<InputStream> find(ResourceLocation location) {
        if (location == null) return null;
        try {
            return vanilla().getResource(PackType.CLIENT_RESOURCES, org.kylepitcock.legacyconnector.v1_7_10.client.TextureLocations.modern(location));
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public InputStream getInputStream(ResourceLocation location) throws IOException {
        var supplier = find(location);
        if (supplier == null) throw new FileNotFoundException(String.valueOf(location));
        return supplier.get();
    }

    @Override
    public boolean resourceExists(ResourceLocation location) {
        return find(location) != null;
    }

    @Override
    public Set getResourceDomains() {
        return Set.of("minecraft");
    }

    @Override
    public IMetadataSection getPackMetadata(IMetadataSerializer serializer, String section) throws IOException {
        var meta = vanilla().getRootResource("pack.mcmeta");
        if (meta == null) return null;
        try (InputStream in = meta.get()) {
            return IMetadataSerializer.mcc$parse(in.readAllBytes(), section);
        }
    }

    @Override
    public BufferedImage getPackImage() throws IOException {
        var icon = vanilla().getRootResource("pack.png");
        if (icon == null) return null;
        try (InputStream in = icon.get()) {
            return javax.imageio.ImageIO.read(in);
        }
    }

    @Override
    public String getPackName() {
        return "Default";
    }
}
