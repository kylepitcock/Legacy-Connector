package legacyconnector.v1_12_2.net.minecraft.client.renderer.entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.client.gui.FontRenderer;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.GlStateManager;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.OpenGlHelper;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.RenderItem;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.culling.ICamera;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureManager;
import legacyconnector.v1_12_2.net.minecraft.client.settings.GameSettings;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.ClientRegistrations1122;
import org.kylepitcock.legacyconnector.v1_12_2.client.LegacyEntityRenderer1122;
import org.kylepitcock.legacyconnector.v1_12_2.client.RenderErrors1122;

/**
 * 1.12.2 {@code RenderManager}: the legacy entity renderers by entity class. Mod renderers come from the factories registered with
 * {@code RenderingRegistry} (created on first use, as Forge created them when the manager was built); entities without a legacy
 * renderer that stand for modern entities (vanilla mobs, a mod's {@code new EntityItem(...)} drawn on a pedestal) are drawn by the
 * modern entity renderer at the legacy matrix. The view fields (camera position and angles, viewer, world) are refreshed from the
 * modern camera before legacy renderers run.
 */
public class RenderManager {
    private static RenderManager instance;

    public final Map<Class<? extends Entity>, Render<? extends Entity>> entityRenderMap = new RenderMap();

    /**
     * The renderer map mods read: a vanilla class without a registered renderer answers the layer's port of the vanilla renderer of that class
     * or its closest vanilla superclass, as 1.12's map held every vanilla renderer ({@code entityRenderMap.get(EntityWolf.class).addLayer(...)}:
     * Wolf Armor and Storage; {@code entityRenderMap.get(deadMob.getClass())}: Techguns' gore binds the mob's texture and copies its model).
     * Those answers are not stored, and views of vanilla entities are still drawn by the modern renderer ({@link #getEntityRenderObject}).
     */
    private final class RenderMap extends HashMap<Class<? extends Entity>, Render<? extends Entity>> {
        @Override
        public Render<? extends Entity> get(Object key) {
            mcc$loadFactories();
            Render<? extends Entity> r = super.get(key);
            if (r == null && key instanceof Class<?> c && !super.containsKey(c)) {
                r = mcc$vanillaExact(c);
                if (r == null && c.getName().startsWith("legacyconnector.v1_12_2.net.minecraft.")) r = mcc$vanilla(c);
            }
            return r;
        }

        // Forge's manager populated factory renderers before mods could enumerate its map.
        // Populate before handing out a live view, not from the getter during its iteration.
        @Override public Set<Class<? extends Entity>> keySet() { mcc$loadFactories(); return super.keySet(); }
        @Override public java.util.Collection<Render<? extends Entity>> values() { mcc$loadFactories(); return super.values(); }
        @Override public Set<Map.Entry<Class<? extends Entity>, Render<? extends Entity>>> entrySet() { mcc$loadFactories(); return super.entrySet(); }
        @Override public boolean containsKey(Object key) { mcc$loadFactories(); return super.containsKey(key); }
        @Override public int size() { mcc$loadFactories(); return super.size(); }
        @Override public boolean isEmpty() { mcc$loadFactories(); return super.isEmpty(); }

        Render<? extends Entity> raw(Object key) {
            return super.get(key);
        }
    }
    private final Map<String, RenderPlayer> skinMap = new HashMap<>();
    private final RenderPlayer playerRenderer;
    private FontRenderer textRenderer;
    public double renderPosX;
    public double renderPosY;
    public double renderPosZ;
    public TextureManager renderEngine;
    public World world;
    public Entity renderViewEntity;
    public Entity pointedEntity;
    public float playerViewY;
    public float playerViewX;
    public GameSettings options;
    public double viewerPosX;
    public double viewerPosY;
    public double viewerPosZ;
    private boolean renderOutlines;
    private boolean renderShadow = true;
    private boolean debugBoundingBox;
    private final Set<Class<?>> mcc$loaded = new HashSet<>();
    private int mcc$loadedCount = -1;
    private final Render<Entity> mcc$modern = new ModernRender(this);
    private final Render<Entity> mcc$placeholder;

    public RenderManager(TextureManager renderEngineIn, RenderItem itemRendererIn) {
        this.renderEngine = renderEngineIn;
        this.textRenderer = FontRenderer.mcc$INSTANCE;
        this.mcc$placeholder = new RenderEntity(this);
        this.playerRenderer = new RenderPlayer(this);
        skinMap.put("default", playerRenderer);
        skinMap.put("slim", new RenderPlayer(this, true));
        // vanilla's own renderer of dropped items: mods wrap it (CodeChickenLib replaces the entry with its item entity renderer)
        entityRenderMap.put(legacyconnector.v1_12_2.net.minecraft.entity.item.EntityItem.class, new RenderEntityItem(this, itemRendererIn));
    }

    /** The game's manager ({@code Minecraft.getRenderManager()}). */
    public static synchronized RenderManager mcc$instance() {
        if (instance == null) {
            instance = new RenderManager(TextureManager.mcc$instance(), RenderItem.mcc$instance());
            instance.options = legacyconnector.v1_12_2.net.minecraft.client.Minecraft.mcc$get$gameSettings(legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft());
        }
        return instance;
    }

    public Map<String, RenderPlayer> getSkinMap() {
        return skinMap;
    }

    public void setRenderPosition(double renderPosXIn, double renderPosYIn, double renderPosZIn) {
        this.renderPosX = renderPosXIn;
        this.renderPosY = renderPosYIn;
        this.renderPosZ = renderPosZIn;
    }

    /** Creates the renderers of factories registered since the last look (RenderingRegistry.registerEntityRenderingHandler). */
    private void mcc$loadFactories() {
        int count = ClientRegistrations1122.entityRendererCount();
        if (count == mcc$loadedCount) return;
        mcc$loadedCount = count;
        for (var e : ClientRegistrations1122.entityRenderers().entrySet()) {
            if (!mcc$loaded.add(e.getKey())) continue;
            Render<?> render = mcc$create(e.getValue());
            if (render == null) continue;
            @SuppressWarnings("unchecked")
            Class<? extends Entity> cls = (Class<? extends Entity>) e.getKey();
            entityRenderMap.put(cls, render);
        }
    }

    /** A registered renderer: an IRenderFactory (called with this manager) or, through the deprecated overload, the renderer itself. */
    private Render<?> mcc$create(Object factory) {
        if (factory instanceof Render<?> r) return r;
        try {
            // the factory's own method: IRenderFactory may be only synthesized, without the method (no renderer was ever created)
            for (var m : factory.getClass().getMethods()) {
                if (m.getName().equals("createRenderFor") && m.getParameterCount() == 1 && !m.isBridge()) {
                    m.setAccessible(true);
                    Object r = m.invoke(factory, this);
                    if (r instanceof Render<?> render) return render;
                }
            }
            for (Class<?> c = factory.getClass(); c != null; c = c.getSuperclass()) {
                for (Class<?> i : c.getInterfaces()) {
                    for (var m : i.getMethods()) {
                        if (m.getName().equals("createRenderFor") && m.getParameterCount() == 1) {
                            m.setAccessible(true);
                            return (Render<?>) m.invoke(factory, this);
                        }
                    }
                }
            }
        } catch (java.lang.reflect.InvocationTargetException e) {
            RenderErrors1122.report("creating the entity renderer of " + factory.getClass().getName(), e.getCause() == null ? e : e.getCause());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            RenderErrors1122.report("creating the entity renderer of " + factory.getClass().getName(), e);
        }
        return null;
    }

    /** The renderer of a class or its closest superclass: registered ones, then (for 1.12's map) the vanilla ports. */
    public <T extends Entity> Render<T> getEntityClassRenderObject(Class<? extends Entity> entityClass) {
        Render<T> render = mcc$registered(entityClass);
        if (render != null) return render;
        @SuppressWarnings("unchecked")
        Render<T> vanilla = entityClass == null ? null : (Render<T>) mcc$vanilla(entityClass);
        return vanilla;
    }

    /** Whether a mod registered a renderer for exactly this class (a vanilla class's renderer replaced by a mod). */
    public boolean mcc$hasRegistered(Class<?> entityClass) {
        mcc$loadFactories();
        return entityClass != null && ((RenderMap) entityRenderMap).raw(entityClass) != null;
    }

    /** The registered renderer of a class or its closest superclass (mods' renderers; vanilla ports are not looked at). */
    @SuppressWarnings("unchecked")
    private <T extends Entity> Render<T> mcc$registered(Class<? extends Entity> entityClass) {
        mcc$loadFactories();
        RenderMap map = (RenderMap) entityRenderMap;
        Render<? extends Entity> render = map.raw(entityClass);
        if (render == null && entityClass != null && entityClass != Entity.class) {
            for (Class<?> c = entityClass.getSuperclass(); c != null && c != Object.class && render == null; c = c.getSuperclass()) {
                render = map.raw(c);
            }
            if (render != null) entityRenderMap.put(entityClass, render);
        }
        return (Render<T>) render;
    }

    @SuppressWarnings("unchecked")
    public <T extends Entity> Render<T> getEntityRenderObject(Entity entityIn) {
        if (entityIn == null) return null;
        if (entityIn instanceof legacyconnector.v1_12_2.net.minecraft.client.entity.AbstractClientPlayer player) {
            RenderPlayer render = skinMap.get(player.getSkinType());
            return (Render<T>) (render != null ? render : playerRenderer);
        }
        Render<T> render = mcc$registered(entityIn.getClass());
        if (render != null) return render;
        // a view of a modern entity: the modern renderer draws it; a mod entity without a renderer was a white box in 1.12
        boolean hosted = entityIn.mcc$entity instanceof org.kylepitcock.legacyconnector.v1_12_2.entity.Host1122;
        if (!hosted) return (Render<T>) mcc$modern;
        // a mod entity extending a vanilla mob without a renderer of its own: 1.12 drew it with the vanilla renderer
        Render<? extends Entity> vanilla = mcc$vanilla(entityIn.getClass());
        return (Render<T>) (vanilla != null ? vanilla : mcc$placeholder);
    }

    private Map<Class<?>, Render<? extends Entity>> mcc$vanillaRenderers;

    /** The port of the vanilla renderer of exactly this vanilla class, or null. */
    public Render<? extends Entity> mcc$vanillaExact(Class<?> cls) {
        if (cls == null || !cls.getName().startsWith("legacyconnector.")) return null;
        Render<? extends Entity> r = mcc$vanilla(cls);
        return r != null && mcc$vanillaRenderers.get(cls) == r ? r : null;
    }

    /** The vanilla renderer of the closest vanilla superclass that has one in the shim. */
    private Render<? extends Entity> mcc$vanilla(Class<?> cls) {
        if (mcc$vanillaRenderers == null) {
            Map<Class<?>, Render<? extends Entity>> m = new HashMap<>();
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.EntitySlime.class, new RenderSlime(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.AbstractSkeleton.class, new RenderSkeleton(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityZombie.class, new RenderZombie(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityCreeper.class, new RenderCreeper(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityVillager.class, new RenderVillager(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityPig.class, new RenderPig(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityCow.class, new RenderCow(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityChicken.class, new RenderChicken(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.item.EntityTNTPrimed.class, new RenderTNTPrimed(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityWolf.class, new RenderWolf(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityOcelot.class, new RenderOcelot(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityIronGolem.class, new RenderIronGolem(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityPolarBear.class, new RenderPolarBear(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityParrot.class, new RenderParrot(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.item.EntityArmorStand.class, new RenderArmorStand(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.item.EntityMinecart.class, new RenderMinecart<>(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityGhast.class, new RenderGhast(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.EntitySnowman.class, new RenderSnowMan(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityWitch.class, new RenderWitch(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityVindicator.class, new RenderVindicator(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityEvoker.class, new RenderEvoker(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityHorse.class, new RenderHorse(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityLlama.class, new RenderLlama(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.boss.EntityWither.class, new RenderWither(this));
            // a mod arrow subclass nobody registered (Cavern's) went to the client as a plain arrow in 1.12
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.projectile.EntityTippedArrow.class, new RenderTippedArrow(this));
            m.put(legacyconnector.v1_12_2.net.minecraft.entity.item.EntityItem.class,new RenderEntityItem(this, legacyconnector.v1_12_2.net.minecraft.client.renderer.RenderItem.mcc$instance()));
            // what mods add to these renderers from now on is drawn over the modern entities too (LegacyMobLayer1122)
            for (var r : m.values()) if (r instanceof RenderLivingBase<?> living) living.mcc$markBuiltIn();
            mcc$vanillaRenderers = m;
        }
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            Render<? extends Entity> r = mcc$vanillaRenderers.get(c);
            if (r != null) return r;
        }
        return null;
    }

    public void cacheActiveRenderInfo(World worldIn, FontRenderer textRendererIn, Entity livingPlayerIn, Entity pointedEntityIn, GameSettings optionsIn, float partialTicks) {
        this.world = worldIn;
        this.options = optionsIn;
        this.renderViewEntity = livingPlayerIn;
        this.pointedEntity = pointedEntityIn;
        this.textRenderer = textRendererIn;
        if (livingPlayerIn == null) return;
        this.playerViewY = Entity.mcc$get$prevRotationYaw(livingPlayerIn) + (Entity.mcc$get$rotationYaw(livingPlayerIn) - Entity.mcc$get$prevRotationYaw(livingPlayerIn)) * partialTicks;
        this.playerViewX = Entity.mcc$get$prevRotationPitch(livingPlayerIn) + (Entity.mcc$get$rotationPitch(livingPlayerIn) - Entity.mcc$get$prevRotationPitch(livingPlayerIn)) * partialTicks;
        if (optionsIn != null && GameSettings.mcc$get$thirdPersonView(optionsIn) == 2) this.playerViewY += 180.0F;
        this.viewerPosX = Entity.mcc$get$lastTickPosX(livingPlayerIn) + (Entity.mcc$get$posX(livingPlayerIn) - Entity.mcc$get$lastTickPosX(livingPlayerIn)) * partialTicks;
        this.viewerPosY = Entity.mcc$get$lastTickPosY(livingPlayerIn) + (Entity.mcc$get$posY(livingPlayerIn) - Entity.mcc$get$lastTickPosY(livingPlayerIn)) * partialTicks;
        this.viewerPosZ = Entity.mcc$get$lastTickPosZ(livingPlayerIn) + (Entity.mcc$get$posZ(livingPlayerIn) - Entity.mcc$get$lastTickPosZ(livingPlayerIn)) * partialTicks;
    }

    public void setPlayerViewY(float playerViewYIn) {
        this.playerViewY = playerViewYIn;
    }

    public boolean isRenderShadow() {
        return renderShadow;
    }

    public void setRenderShadow(boolean renderShadowIn) {
        this.renderShadow = renderShadowIn;
    }

    public void setDebugBoundingBox(boolean debugBoundingBoxIn) {
        this.debugBoundingBox = debugBoundingBoxIn;
    }

    public boolean isDebugBoundingBox() {
        return debugBoundingBox;
    }

    public boolean isRenderMultipass(Entity entityIn) {
        Render<Entity> render = getEntityRenderObject(entityIn);
        return render != null && render.isMultipass();
    }

    public boolean shouldRender(Entity entityIn, ICamera camera, double camX, double camY, double camZ) {
        Render<Entity> render = getEntityRenderObject(entityIn);
        return render != null && render.shouldRender(entityIn, camera, camX, camY, camZ);
    }

    /** Draws an entity at its interpolated position (relative to the render position), with its own light. */
    public void renderEntityStatic(Entity entityIn, float partialTicks, boolean hideDebugBox) {
        if (Entity.mcc$get$ticksExisted(entityIn) == 0) {
            Entity.mcc$set$lastTickPosX(entityIn, Entity.mcc$get$posX(entityIn));
            Entity.mcc$set$lastTickPosY(entityIn, Entity.mcc$get$posY(entityIn));
            Entity.mcc$set$lastTickPosZ(entityIn, Entity.mcc$get$posZ(entityIn));
        }
        double x = Entity.mcc$get$lastTickPosX(entityIn) + (Entity.mcc$get$posX(entityIn) - Entity.mcc$get$lastTickPosX(entityIn)) * partialTicks;
        double y = Entity.mcc$get$lastTickPosY(entityIn) + (Entity.mcc$get$posY(entityIn) - Entity.mcc$get$lastTickPosY(entityIn)) * partialTicks;
        double z = Entity.mcc$get$lastTickPosZ(entityIn) + (Entity.mcc$get$posZ(entityIn) - Entity.mcc$get$lastTickPosZ(entityIn)) * partialTicks;
        float yaw = Entity.mcc$get$prevRotationYaw(entityIn) + (Entity.mcc$get$rotationYaw(entityIn) - Entity.mcc$get$prevRotationYaw(entityIn)) * partialTicks;
        int light = entityIn.isBurning() ? 15728880 : entityIn.getBrightnessForRender();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) (light % 65536), (float) (light / 65536));
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        renderEntity(entityIn, x - renderPosX, y - renderPosY, z - renderPosZ, yaw, partialTicks, hideDebugBox);
    }

    public void renderEntity(Entity entityIn, double x, double y, double z, float yaw, float partialTicks, boolean hideDebugBox) {
        Render<Entity> render = getEntityRenderObject(entityIn);
        if (render == null) return;
        try {
            render.setRenderOutlines(renderOutlines);
            render.doRender(entityIn, x, y, z, yaw, partialTicks);
            if (!renderOutlines) render.doRenderShadowAndFire(entityIn, x, y, z, yaw, partialTicks);
        } catch (RuntimeException | LinkageError e) {
            RenderErrors1122.report("rendering the entity " + entityIn.getClass().getName() + " with " + render.getClass().getName(), e);
        }
    }

    public void renderMultipass(Entity entityIn, float partialTicks) {
        double x = Entity.mcc$get$lastTickPosX(entityIn) + (Entity.mcc$get$posX(entityIn) - Entity.mcc$get$lastTickPosX(entityIn)) * partialTicks;
        double y = Entity.mcc$get$lastTickPosY(entityIn) + (Entity.mcc$get$posY(entityIn) - Entity.mcc$get$lastTickPosY(entityIn)) * partialTicks;
        double z = Entity.mcc$get$lastTickPosZ(entityIn) + (Entity.mcc$get$posZ(entityIn) - Entity.mcc$get$lastTickPosZ(entityIn)) * partialTicks;
        float yaw = Entity.mcc$get$prevRotationYaw(entityIn) + (Entity.mcc$get$rotationYaw(entityIn) - Entity.mcc$get$prevRotationYaw(entityIn)) * partialTicks;
        int light = entityIn.isBurning() ? 15728880 : entityIn.getBrightnessForRender();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) (light % 65536), (float) (light / 65536));
        Render<Entity> render = getEntityRenderObject(entityIn);
        if (render != null) render.renderMultipass(entityIn, x - renderPosX, y - renderPosY, z - renderPosZ, yaw, partialTicks);
    }

    public void setWorld(World worldIn) {
        this.world = worldIn;
        if (worldIn == null) this.renderViewEntity = null;
    }

    public double getDistanceToCamera(double x, double y, double z) {
        double dx = x - viewerPosX, dy = y - viewerPosY, dz = z - viewerPosZ;
        return dx * dx + dy * dy + dz * dz;
    }

    public FontRenderer getFontRenderer() {
        return textRenderer;
    }

    public void setRenderOutlines(boolean renderOutlinesIn) {
        this.renderOutlines = renderOutlinesIn;
    }

    /** Draws a view of a modern entity with the modern entity renderer (vanilla entities, items a mod draws as an EntityItem). */
    private static final class ModernRender extends Render<Entity> {
        ModernRender(RenderManager manager) {
            super(manager);
        }

        @Override
        public void doRender(Entity entity, double x, double y, double z, float entityYaw, float partialTicks) {
            if (entity.mcc$entity != null) LegacyEntityRenderer1122.drawModern(entity.mcc$entity, x, y, z, entityYaw, partialTicks);
        }

        @Override
        protected legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation getEntityTexture(Entity entity) {
            return null;
        }
    }
}
