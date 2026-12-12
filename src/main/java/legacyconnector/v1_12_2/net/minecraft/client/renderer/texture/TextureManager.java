package legacyconnector.v1_12_2.net.minecraft.client.renderer.texture;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.client.resources.IResourceManager;
import legacyconnector.v1_12_2.net.minecraft.client.resources.IResourceManagerReloadListener;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import org.kylepitcock.legacyconnector.v1_12_2.client.LegacyGlTexture1122;
import org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext;
import org.kylepitcock.legacyconnector.v1_7_10.client.TextureLocations;

/**
 * 1.12.2 texture manager. Binding a location makes it the texture of the render context (modern draws name their texture); the
 * block atlas binds the modern block atlas, vanilla textures their 1.21 files. Texture objects a mod registers become modern textures
 * under their location ({@link LegacyGlTexture1122}; dynamic textures as modern dynamic textures).
 */
public class TextureManager implements ITickable, IResourceManagerReloadListener {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Textures");
    public static final ResourceLocation RESOURCE_LOCATION_EMPTY = new ResourceLocation("");

    private final Map<ResourceLocation, ITextureObject> mapTextureObjects = new HashMap<>();
    private final Map<String, Integer> mapTextureCounters = new HashMap<>();
    private final IResourceManager resourceManager;
    /** Texture objects registered before the client's texture manager existed or off the render thread. */
    private final Map<ResourceLocation, ITextureObject> pending = new LinkedHashMap<>();

    public TextureManager(IResourceManager resourceManager) {
        this.resourceManager = resourceManager;
    }

    /** The client's texture manager (Minecraft.getTextureManager()). */
    public static TextureManager mcc$instance() {
        return legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft().renderEngine;
    }

    /**
     * Locations a mod registered a TextureMap under (JEI's "jei:textures"). Their sprites are block atlas sprites (TextureMap.registerSprite adds
     * them to its sources and synchronizes their UVs with it), so binding such a location binds the modern block atlas: a second GL atlas built
     * next to the block atlas turned every block icon grey.
     */
    private static final java.util.Set<ResourceLocation> ATLAS_ALIASES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** The modern texture a legacy location shows. */
    public static net.minecraft.resources.ResourceLocation mcc$modern(ResourceLocation location) {
        String path = location.getPath();
        if (path.equals("textures/atlas/blocks.png") || ATLAS_ALIASES.contains(location)) return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
        // 1.12's zombie pigman skin (64x64 biped) is gone; composed from the zombified piglin's (Techguns' pigman soldier drew the missing texture)
        if (path.equals("textures/entity/zombie_pigman.png") && "minecraft".equals(location.getNamespace())) {
            return org.kylepitcock.legacyconnector.v1_7_10.client.LegacyEntityTextures.pigman(64);
        }
        return TextureLocations.modern(location.getNamespace(), path);
    }

    public void bindTexture(ResourceLocation resource) {
        if (resource == null) return; // legacy renderers with an unset texture keep the previous one
        if (org.kylepitcock.legacyconnector.core.pack.GeneratedPack.building()) return; // see RenderContext#bindTexture
        flush();
        var modern = mcc$modern(resource);
        // 1.12 registered a SimpleTexture for a location bound for the first time; mods ask getTexture(location).getGlTextureId() right after binding
        synchronized (this) {
            if (!mapTextureObjects.containsKey(resource) && !(resource.getPath().equals("textures/atlas/blocks.png") || ATLAS_ALIASES.contains(resource))) {
                mapTextureObjects.put(resource, new BoundTexture(modern));
            }
        }
        // 1.12's HUD sheet (hearts, armor, food) is gone since 1.20.2: composed from the modern sprites the first time it is bound
        // (Tinkers' Mantle cancels the vanilla hearts and draws its own from it; nothing showed)
        if (modern.equals(org.kylepitcock.legacyconnector.v1_7_10.client.LegacyIcons.LOCATION)) org.kylepitcock.legacyconnector.v1_7_10.client.LegacyIcons.ensure();
        // and the button and creative tab sheets (legacy buttons and mods' own inventory tabs blit from them)
        if (modern.equals(org.kylepitcock.legacyconnector.v1_7_10.client.LegacyWidgets.LOCATION)) org.kylepitcock.legacyconnector.v1_7_10.client.LegacyWidgets.ensure();
        if (modern.equals(org.kylepitcock.legacyconnector.v1_7_10.client.LegacyCreativeTabs.LOCATION)) org.kylepitcock.legacyconnector.v1_7_10.client.LegacyCreativeTabs.ensure();
        RenderContext.bindTexture(modern);
    }

    public boolean loadTickableTexture(ResourceLocation textureLocation, ITickableTextureObject textureObj) {
        return loadTexture(textureLocation, textureObj);
    }

    public boolean loadTexture(ResourceLocation textureLocation, ITextureObject textureObj) {
        if (textureLocation == null || textureObj == null) return false;
        synchronized (this) {
            mapTextureObjects.put(textureLocation, textureObj);
        }
        if (textureObj instanceof TextureMap) {
            ATLAS_ALIASES.add(textureLocation); // the block atlas is the modern one
            return true;
        }
        ATLAS_ALIASES.remove(textureLocation);
        var manager = modernManager();
        if (manager == null || !com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread() || org.kylepitcock.legacyconnector.core.pack.GeneratedPack.building()) {
            synchronized (pending) {
                pending.put(textureLocation, textureObj);
            }
            com.mojang.blaze3d.systems.RenderSystem.recordRenderCall(this::flush);
            return true;
        }
        return register(manager, textureLocation, textureObj);
    }

    private static net.minecraft.client.renderer.texture.TextureManager modernManager() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        return mc == null ? null : mc.getTextureManager();
    }

    private boolean register(net.minecraft.client.renderer.texture.TextureManager manager, ResourceLocation location, ITextureObject texture) {
        var modern = mcc$modern(location);
        net.minecraft.client.renderer.texture.AbstractTexture wrapper = texture instanceof DynamicTexture dynamic ? dynamic.mcc$modern() : new LegacyGlTexture1122(texture);
        try {
            manager.register(modern, wrapper);
        } catch (RuntimeException | LinkageError e) {
            LOGGER.warn("Registering texture {} ({}) failed", location, texture.getClass().getName(), e);
            manager.register(modern, net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getTexture());
        }
        if (manager.getTexture(modern, null) != wrapper) {
            synchronized (this) {
                mapTextureObjects.put(location, TextureUtil.MISSING_TEXTURE);
            }
            return false;
        }
        return true;
    }

    private void flush() {
        java.util.List<Map.Entry<ResourceLocation, ITextureObject>> entries;
        synchronized (pending) {
            if (pending.isEmpty()) return;
            entries = new java.util.ArrayList<>(pending.entrySet());
            pending.clear();
        }
        var manager = modernManager();
        if (manager == null) return;
        for (var e : entries) {
            synchronized (this) {
                if (mapTextureObjects.get(e.getKey()) != e.getValue()) continue; // replaced or deleted meanwhile
            }
            register(manager, e.getKey(), e.getValue());
        }
    }

    /** The block atlas, or a texture object registered under the location. */
    /** A texture the modern texture manager loads by location (bound by a mod without registering one): its GL id is the modern texture's. */
    private static final class BoundTexture extends AbstractTexture {
        private final net.minecraft.resources.ResourceLocation modern;

        BoundTexture(net.minecraft.resources.ResourceLocation modern) {
            this.modern = modern;
        }

        @Override
        public int getGlTextureId() {
            try {
                return net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(modern).getId();
            } catch (RuntimeException e) {
                return 0;
            }
        }

        @Override
        public void loadTexture(legacyconnector.v1_12_2.net.minecraft.client.resources.IResourceManager resourceManager) {}
    }

    public ITextureObject getTexture(ResourceLocation textureLocation) {
        if (textureLocation == null) return null;
        if (textureLocation.getPath().equals("textures/atlas/blocks.png")) return TextureMap.mcc$blocks();
        ITextureObject known;
        synchronized (this) {
            known = mapTextureObjects.get(textureLocation);
        }
        if (known == null || known instanceof BoundTexture) {
            ITextureObject skin = skinTexture(textureLocation);
            if (skin != null) return skin;
        }
        return known;
    }

    /**
     * A player skin (the modern skin manager's, or the default skins) as 1.12 handed it out: a ThreadDownloadImageData holding the skin image.
     * Mods that cut the skin into pieces (Sync's shell destruction fragments) read the image from it; the pixels come from the GL texture.
     */
    private ITextureObject skinTexture(ResourceLocation location) {
        String path = location.getPath();
        if (!(path.startsWith("skins/") || path.contains("textures/entity/player/") || path.equals("textures/entity/steve.png") || path.equals("textures/entity/alex.png"))) return null;
        if (!com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) return null;
        try {
            var modern = mcc$modern(location);
            int id = net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(modern).getId();
            org.lwjgl.opengl.GL11C.glBindTexture(org.lwjgl.opengl.GL11C.GL_TEXTURE_2D, id);
            int w = org.lwjgl.opengl.GL11C.glGetTexLevelParameteri(org.lwjgl.opengl.GL11C.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11C.GL_TEXTURE_WIDTH);
            int h = org.lwjgl.opengl.GL11C.glGetTexLevelParameteri(org.lwjgl.opengl.GL11C.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11C.GL_TEXTURE_HEIGHT);
            if (w <= 0 || h <= 0) return null;
            int[] pixels = new int[w * h];
            java.nio.IntBuffer buffer = org.lwjgl.BufferUtils.createIntBuffer(w * h);
            org.lwjgl.opengl.GL11C.glGetTexImage(org.lwjgl.opengl.GL11C.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL12C.GL_BGRA, org.lwjgl.opengl.GL12C.GL_UNSIGNED_INT_8_8_8_8_REV, buffer);
            buffer.get(pixels);
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            image.setRGB(0, 0, w, h, pixels, 0, w);
            var download = new legacyconnector.v1_12_2.net.minecraft.client.renderer.ThreadDownloadImageData(null, null, null, null);
            download.setBufferedImage(image);
            synchronized (this) {
                mapTextureObjects.put(location, download);
            }
            return download;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    public ResourceLocation getDynamicTextureLocation(String name, DynamicTexture texture) {
        int count;
        synchronized (this) {
            Integer i = mapTextureCounters.get(name);
            count = i == null ? 1 : i + 1;
            mapTextureCounters.put(name, count);
        }
        ResourceLocation location = new ResourceLocation("legacyconnector", String.format(Locale.ROOT, "dynamic/%s_%d", name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_"), count));
        loadTexture(location, texture);
        return location;
    }

    /** Animated textures tick with the modern texture manager. */
    @Override
    public void tick() {
    }

    public void deleteTexture(ResourceLocation textureLocation) {
        if (textureLocation == null) return;
        ITextureObject old;
        synchronized (this) {
            old = mapTextureObjects.remove(textureLocation);
        }
        if (old instanceof TextureMap) {
            ATLAS_ALIASES.remove(textureLocation);
            return;
        }
        var manager = modernManager();
        if (old != null && manager != null) {
            var modern = mcc$modern(textureLocation);
            if (com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) manager.release(modern);
            else com.mojang.blaze3d.systems.RenderSystem.recordRenderCall(() -> manager.release(modern));
        }
    }

    /** The modern texture manager reloads the registered textures itself (they are modern textures). */
    @Override
    public void onResourceManagerReload(IResourceManager resourceManager) {
    }
}
