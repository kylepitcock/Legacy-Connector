package legacyconnector.v1_12_2.net.minecraft.world.storage.loot;

import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** 1.12.2 loot table manager: the server's (modern, data pack) loot tables by name, as legacy table views. */
public class LootTableManager {
    public static final com.google.gson.Gson GSON_INSTANCE = new com.google.gson.GsonBuilder()
            .registerTypeAdapter(RandomValueRange.class, new RandomValueRange.Serializer())
            .registerTypeAdapter(LootPool.class, new LootPool.Serializer())
            .registerTypeAdapter(LootTable.class, new LootTable.Serializer())
            .registerTypeHierarchyAdapter(LootEntry.class, new LootEntry.Serializer())
            .registerTypeHierarchyAdapter(legacyconnector.v1_12_2.net.minecraft.world.storage.loot.functions.LootFunction.class,
                    new legacyconnector.v1_12_2.net.minecraft.world.storage.loot.functions.LootFunctionManager.Serializer())
            .registerTypeHierarchyAdapter(legacyconnector.v1_12_2.net.minecraft.world.storage.loot.conditions.LootCondition.class,
                    new legacyconnector.v1_12_2.net.minecraft.world.storage.loot.conditions.LootConditionManager.Serializer())
            .registerTypeAdapter(LootContext.EntityTarget.class, new LootContext.EntityTarget.Serializer())
            .create();

    private static volatile LootTableManager instance;
    private final java.io.File baseFolder;
    /** 1.12's cache of loaded tables; the game keeps its tables itself, so this stays a cache a mod may read (empty). */
    private final com.google.common.cache.LoadingCache<ResourceLocation, LootTable> registeredLootTables = com.google.common.cache.CacheBuilder.newBuilder()
            .build(new com.google.common.cache.CacheLoader<ResourceLocation, LootTable>() {
                @Override
                public LootTable load(ResourceLocation key) {
                    return getLootTableFromLocation(key);
                }
            });

    public LootTableManager(java.io.File folder) {
        this.baseFolder = folder;
    }

    /** The manager of the running server (one for all worlds, as in 1.12), or null without a server. */
    public static LootTableManager mcc$of(net.minecraft.server.MinecraftServer server) {
        if (server == null) return null;
        LootTableManager m = instance;
        if (m == null) instance = m = new LootTableManager(null);
        return m;
    }

    /** The manager a table load hands its handlers: the world's first data packs load before there is a server. */
    public static LootTableManager mcc$loading() {
        LootTableManager m = instance;
        if (m == null) instance = m = new LootTableManager(null);
        return m;
    }

    public LootTable getLootTableFromLocation(ResourceLocation location) {
        if (location == null) return LootTable.EMPTY_LOOT_TABLE;
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            // no registry to ask yet: a mod's own table is read from its jar (Firmalife copies pools of its tables into vanilla ones)
            LootTable own = org.kylepitcock.legacyconnector.v1_12_2.bridge.LootTables1122.parse(location.toString());
            return own != null ? own : LootTable.EMPTY_LOOT_TABLE;
        }
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(location.getNamespace(), location.getPath()));
        return LootTable.mcc$view(server.reloadableRegistries().getLootTable(key));
    }

    /** Loot tables reload with the server's data packs ({@code /reload}). */
    public void reloadLootTables() {
    }
}
