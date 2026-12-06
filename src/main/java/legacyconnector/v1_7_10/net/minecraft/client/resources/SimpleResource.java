package legacyconnector.v1_7_10.net.minecraft.client.resources;

import java.io.IOException;
import java.io.InputStream;
import legacyconnector.v1_7_10.net.minecraft.client.resources.data.IMetadataSection;
import legacyconnector.v1_7_10.net.minecraft.client.resources.data.IMetadataSerializer;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** A resource made from its stream and its .mcmeta stream (mods build their own resource managers from it). */
public class SimpleResource implements IResource {
    private final ResourceLocation srResourceLocation;
    private final InputStream resourceInputStream;
    private final InputStream mcmetaInputStream;
    private final IMetadataSerializer srMetadataSerializer;
    private byte[] mcmeta;
    private boolean mcmetaRead;

    public SimpleResource(ResourceLocation location, InputStream resource, InputStream mcmeta, IMetadataSerializer serializer) {
        this.srResourceLocation = location;
        this.resourceInputStream = resource;
        this.mcmetaInputStream = mcmeta;
        this.srMetadataSerializer = serializer;
    }

    @Override
    public InputStream getInputStream() {
        return resourceInputStream;
    }

    @Override
    public boolean hasMetadata() {
        return mcmetaInputStream != null;
    }

    /** The .mcmeta is read once, on the first section asked for (as 1.7.10 did). */
    @Override
    public synchronized IMetadataSection getMetadata(String section) {
        if (!mcmetaRead) {
            mcmetaRead = true;
            if (mcmetaInputStream != null) {
                try (InputStream in = mcmetaInputStream) {
                    mcmeta = in.readAllBytes();
                } catch (IOException e) {
                    mcmeta = null;
                }
            }
        }
        return mcmeta == null ? null : IMetadataSerializer.mcc$parse(mcmeta, section);
    }

    @Override
    public String getResourcePackName() {
        return "Default";
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof SimpleResource r && java.util.Objects.equals(srResourceLocation, r.srResourceLocation);
    }

    @Override
    public int hashCode() {
        return srResourceLocation == null ? 0 : srResourceLocation.hashCode();
    }
}
