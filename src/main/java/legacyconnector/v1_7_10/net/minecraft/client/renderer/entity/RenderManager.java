package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureManager;
import legacyconnector.v1_7_10.net.minecraft.world.World;

public class RenderManager {
    public static RenderManager instance = new RenderManager();
    public static double renderPosX;
    public static double renderPosY;
    public static double renderPosZ;
    public TextureManager renderEngine = TextureManager.INSTANCE;
    public FontRenderer fontRenderer = FontRenderer.INSTANCE;
    public World worldObj;
    public float playerViewY;
    public float playerViewX;
    public double viewerPosX;
    public double viewerPosY;
    public double viewerPosZ;

    public legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase livingPlayer;
    public legacyconnector.v1_7_10.net.minecraft.client.settings.GameSettings options;
    public legacyconnector.v1_7_10.net.minecraft.client.renderer.ItemRenderer itemRenderer = new legacyconnector.v1_7_10.net.minecraft.client.renderer.ItemRenderer();
    /** Legacy entity class -> renderer (RenderingRegistry.registerEntityRenderingHandler). */
    public final java.util.Map<Class<?>, Render> entityRenderMap = new RenderMap();

    /**
     * The renderer map. Mods read 1.7.10's vanilla renderers straight out of it (ChromatiCraft swaps the slime's model): a
     * vanilla entity class absent from it answers a legacy renderer built on first read. Lookups for drawing
     * ({@link #getEntityClassRenderObject}) only see what mods registered, so vanilla entities keep their modern rendering.
     */
    private static final class RenderMap extends java.util.concurrent.ConcurrentHashMap<Class<?>, Render> {
        private final java.util.Map<Class<?>, Render> vanilla = new java.util.concurrent.ConcurrentHashMap<>();

        Render registered(Class<?> cls) {
            return super.get(cls);
        }

        @Override
        public Render get(Object key) {
            Render r = super.get(key);
            if (r != null || !(key instanceof Class<?> cls)) return r;
            // 1.7.10's map held RenderPlayer for EntityPlayer; OpenBlocks swaps it for its own renderer at init
            if (cls == legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.class) return RenderManager.instance.mcc$playerRenderer();
            java.util.function.Supplier<Render> factory = VANILLA.get(cls);
            return factory == null ? null : vanilla.computeIfAbsent(cls, c -> factory.get());
        }
    }

    private static final java.util.Map<Class<?>, java.util.function.Supplier<Render>> VANILLA = java.util.Map.ofEntries(
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem.class, RenderItem::getInstance),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.monster.EntitySlime.class,
                    () -> new RenderSlime(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelSlime(16), new legacyconnector.v1_7_10.net.minecraft.client.model.ModelSlime(0), 0.25F)),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityPig.class,
                    () -> new RenderPig(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelPig(), new legacyconnector.v1_7_10.net.minecraft.client.model.ModelPig(0.5F), 0.7F)),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntitySheep.class,
                    () -> new RenderSheep(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelSheep2(), new legacyconnector.v1_7_10.net.minecraft.client.model.ModelSheep1(), 0.7F)),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityCow.class,
                    () -> new RenderCow(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelCow(), 0.7F)),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityWolf.class,
                    () -> new RenderWolf(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelWolf(), new legacyconnector.v1_7_10.net.minecraft.client.model.ModelWolf(), 0.5F)),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityChicken.class,
                    () -> new RenderChicken(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelChicken(), 0.3F)),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityHorse.class,
                    () -> new RenderHorse(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelHorse(), 0.75F)),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityOcelot.class,
                    () -> new RenderOcelot(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelOcelot(), 0.4F)),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.monster.EntitySilverfish.class, RenderSilverfish::new),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.monster.EntitySpider.class, RenderSpider::new),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.monster.EntityCreeper.class, RenderCreeper::new),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityVillager.class, RenderVillager::new),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.monster.EntityZombie.class, RenderZombie::new),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityBat.class, RenderBat::new),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.boss.EntityWither.class, RenderWither::new),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.item.EntityBoat.class, RenderBoat::new),
            java.util.Map.entry(legacyconnector.v1_7_10.net.minecraft.entity.item.EntityMinecart.class, RenderMinecart::new));

    public FontRenderer getFontRenderer() {
        return fontRenderer;
    }

    /** The entity under the crosshair when the view was cached. */
    public legacyconnector.v1_7_10.net.minecraft.entity.Entity field_147941_i;

    /**
     * Caches the view for the frame: world, viewer, its interpolated look (turned around in the front third-person view)
     * and position. The layer refreshes these from the modern camera itself before legacy renderers run.
     */
    public void cacheActiveRenderInfo(World world, TextureManager textures, FontRenderer font, legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase viewer,
            legacyconnector.v1_7_10.net.minecraft.entity.Entity pointed, legacyconnector.v1_7_10.net.minecraft.client.settings.GameSettings settings, float partialTicks) {
        this.worldObj = world;
        this.renderEngine = textures;
        this.options = settings;
        this.livingPlayer = viewer;
        this.field_147941_i = pointed;
        this.fontRenderer = font;
        var m = viewer == null ? null : viewer.mcc$entity;
        if (m == null) return;
        this.playerViewY = net.minecraft.util.Mth.lerp(partialTicks, m.yRotO, m.getYRot());
        this.playerViewX = net.minecraft.util.Mth.lerp(partialTicks, m.xRotO, m.getXRot());
        if (net.minecraft.client.Minecraft.getInstance().options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_FRONT) this.playerViewY += 180.0F;
        this.viewerPosX = net.minecraft.util.Mth.lerp(partialTicks, m.xOld, m.getX());
        this.viewerPosY = net.minecraft.util.Mth.lerp(partialTicks, m.yOld, m.getY());
        this.viewerPosZ = net.minecraft.util.Mth.lerp(partialTicks, m.zOld, m.getZ());
    }

    /** The renderer a mod registered for exactly this class, or null. */
    public Render registeredRenderer(Class<?> cls) {
        return ((RenderMap) entityRenderMap).registered(cls);
    }

    /** The renderer of a legacy entity class (the closest registered superclass). */
    public Render getEntityClassRenderObject(Class<?> cls) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            Render r = ((RenderMap) entityRenderMap).registered(c);
            if (r != null) {
                if (c != cls) entityRenderMap.put(cls, r);
                return r;
            }
        }
        // 1.7.10 mapped EntityPlayer to RenderPlayer: mods fetch it to draw the first-person arm (Thaumcraft's Thaumometer)
        if (legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.class.isAssignableFrom(cls)) return mcc$playerRenderer();
        // vanilla's own: dropped items (pedestals and altars draw their item as an EntityItem), then anything with a modern entity
        if (legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem.class.isAssignableFrom(cls)) return RenderItem.getInstance();
        if (legacyconnector.v1_7_10.net.minecraft.entity.Entity.class.isAssignableFrom(cls)) return RenderModernEntity.INSTANCE;
        return null;
    }

    private RenderPlayer mcc$playerRenderer;

    /** The one player renderer (also what RenderPlayerEvent carries). */
    public synchronized RenderPlayer mcc$playerRenderer() {
        if (mcc$playerRenderer == null) mcc$playerRenderer = new RenderPlayer();
        return mcc$playerRenderer;
    }

    public Render getEntityRenderObject(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity) {
        if (entity == null) return null;
        Render r = getEntityClassRenderObject(entity.getClass());
        // a hosted legacy projectile without a renderer of its own (a mod's subclass, or the vanilla class a client builds for an
        // unregistered one) draws with its vanilla superclass's 1.7.10 renderer, as 1.7.10's class walk found it; views of modern
        // entities keep their modern renderer
        if (r == RenderModernEntity.INSTANCE && entity.mcc$entity instanceof org.kylepitcock.legacyconnector.v1_7_10.entity.LegacyHost) {
            Render projectile = mcc$projectileRenderer(entity.getClass());
            if (projectile != null) return projectile;
            if (mcc$plainThrowable(entity.getClass())) return mcc$box();
        }
        return r;
    }

    private RenderEntity mcc$box;

    private synchronized RenderEntity mcc$box() {
        if (mcc$box == null) {
            mcc$box = new RenderEntity();
            mcc$box.setRenderManager(this);
        }
        return mcc$box;
    }

    /**
     * Whether a class is a mod's projectile directly on {@code EntityThrowable}: with no renderer registered 1.7.10 reached
     * {@code Entity}'s, the white box (a mod's thrown letter is meant to look like that).
     */
    private static boolean mcc$plainThrowable(Class<?> cls) {
        Class<?> c = cls;
        while (c != null && !c.getName().startsWith("legacyconnector.")) c = c.getSuperclass();
        return c == legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityThrowable.class;
    }

    /** 1.7.10's renderers of the vanilla projectiles and block-like entities, by class (created on first use): what a hosted entity without a renderer of its own is drawn with. */
    private static final java.util.Map<Class<?>, java.util.function.Supplier<Render>> PROJECTILES = java.util.Map.of(
            legacyconnector.v1_7_10.net.minecraft.entity.item.EntityTNTPrimed.class, RenderTNTPrimed::new,
            legacyconnector.v1_7_10.net.minecraft.entity.item.EntityEnderCrystal.class, legacyconnector.v1_7_10.net.minecraft.client.renderer.tileentity.RenderEnderCrystal::new,
            legacyconnector.v1_7_10.net.minecraft.entity.item.EntityFallingBlock.class, RenderFallingBlock::new,
            legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityLargeFireball.class, () -> new RenderFireball(2.0F),
            legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntitySmallFireball.class, () -> new RenderFireball(0.5F),
            legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityArrow.class, RenderArrow::new,
            legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntitySnowball.class,
                    () -> new RenderSnowball(legacyconnector.v1_7_10.net.minecraft.init.Items.snowball),
            legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityEgg.class,
                    () -> new RenderSnowball(legacyconnector.v1_7_10.net.minecraft.init.Items.egg),
            legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityPotion.class,
                    () -> new RenderSnowball(legacyconnector.v1_7_10.net.minecraft.init.Items.potionitem, 16384));
    private static final java.util.Map<Class<?>, java.util.Optional<Render>> PROJECTILE_BY_CLASS = new java.util.concurrent.ConcurrentHashMap<>();

    static Render mcc$projectileRenderer(Class<?> cls) {
        return PROJECTILE_BY_CLASS.computeIfAbsent(cls, k -> {
            for (Class<?> c = k; c != null && c != Object.class; c = c.getSuperclass()) {
                java.util.function.Supplier<Render> factory = PROJECTILES.get(c);
                if (factory != null) {
                    Render r = factory.get();
                    r.setRenderManager(instance);
                    return java.util.Optional.of(r);
                }
            }
            return java.util.Optional.empty();
        }).orElse(null);
    }

    public boolean renderEntityWithPosYaw(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        Render r = getEntityRenderObject(entity);
        if (r == null) return false;
        r.doRender(entity, x, y, z, yaw, partialTicks);
        return true;
    }

    /**
     * Draws the entity where it is, relative to the camera as 1.7.10 did (interpolated position minus {@code renderPos}). Mods draw the
     * parts of a multipart entity this way (Twilight Forest's Naga body segments), which are no world entities of their own.
     */
    public boolean renderEntitySimple(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, float partialTicks) {
        if (entity == null) return false;
        double x = lerp(legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$lastTickPosX(entity), legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$posX(entity), partialTicks) - renderPosX;
        double y = lerp(legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$lastTickPosY(entity), legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$posY(entity), partialTicks) - renderPosY;
        double z = lerp(legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$lastTickPosZ(entity), legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$posZ(entity), partialTicks) - renderPosZ;
        float yaw = (float) lerp(legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$prevRotationYaw(entity), legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$rotationYaw(entity), partialTicks);
        return renderEntityWithPosYaw(entity, x, y, z, yaw, partialTicks);
    }

    /** Draws the entity at a position ({@code hideDebugBox}: the hitbox overlay is not drawn by the layer anyway). */
    public boolean doRenderEntity(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, double x, double y, double z, float yaw, float partialTicks, boolean hideDebugBox) {
        return renderEntityWithPosYaw(entity, x, y, z, yaw, partialTicks);
    }

    /** Draws the entity where it is, as {@link #renderEntitySimple}. */
    public boolean renderEntityStatic(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, float partialTicks, boolean hideDebugBox) {
        return renderEntitySimple(entity, partialTicks);
    }

    private static double lerp(double from, double to, float t) {
        return from + (to - from) * t;
    }

    // Members125 batch 2

    /** 1.2.5's form (no pointed entity: it came with 1.3's debug view). */
    public void cacheActiveRenderInfo(World world, TextureManager textures, FontRenderer font, legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase viewer,
            legacyconnector.v1_7_10.net.minecraft.client.settings.GameSettings settings, float partialTicks) {
        cacheActiveRenderInfo(world, textures, font, viewer, null, settings, partialTicks);
    }
}
