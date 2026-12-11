package legacyconnector.v1_20_1;

import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

/** Static replacements for Forge 1.20.1 calls whose meaning changed; the 1.20.1 translator redirects the call sites here ({@code CallRewrites1201}). */
public final class Compat1201 {
    private Compat1201() {
    }

    /** Replaces 1.20.1's removed enum lookup while retaining its type/index semantics. */
    public static net.minecraft.world.entity.EquipmentSlot equipmentSlotByTypeAndIndex(
            net.minecraft.world.entity.EquipmentSlot.Type type, int index) {
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            if (slot.getType() == type && slot.getIndex() == index) return slot;
        }
        throw new IllegalArgumentException("No equipment slot for type " + type + " and index " + index);
    }

    /** Forge's {@code IEventBus.post} returned true when a listener cancelled the event; NeoForge's returns the event. */
    private static final java.util.Map<String, String> ENUM_RENAMES = java.util.Map.of(
            "net.minecraft.world.entity.ai.attributes.AttributeModifier$Operation.ADDITION", "ADD_VALUE",
            "net.minecraft.world.entity.ai.attributes.AttributeModifier$Operation.MULTIPLY_BASE", "ADD_MULTIPLIED_BASE",
            "net.minecraft.world.entity.ai.attributes.AttributeModifier$Operation.MULTIPLY_TOTAL", "ADD_MULTIPLIED_TOTAL",
            "net.minecraft.world.entity.EquipmentSlot$Type.ARMOR", "HUMANOID_ARMOR",
            "net.minecraft.world.level.storage.loot.LootContext$EntityTarget.KILLER", "ATTACKER");

    /** {@code Enum.valueOf(Class, name)} for reflective 1.20.1 mods: follows enum constants renamed in 1.21.1. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Enum enumValueOf(Class cls, String name) {
        String renamed = name == null ? null : ENUM_RENAMES.get(cls.getName() + "." + name);
        return Enum.valueOf(cls, renamed != null ? renamed : name);
    }

    /**
     * {@code Enum.name()} for 1.20.1 code: constants 1.21.1 renamed report their 1.20.1 name, so name-keyed lookups (Mantle's
     * {@code EnumLoadable} matches {@code name().toLowerCase()} against the JSON, e.g. "addition") and serialized names keep working.
     */
    public static String enumName(Enum<?> value) {
        if (value instanceof net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation op) {
            return switch (op) {
                case ADD_VALUE -> "ADDITION";
                case ADD_MULTIPLIED_BASE -> "MULTIPLY_BASE";
                case ADD_MULTIPLIED_TOTAL -> "MULTIPLY_TOTAL";
            };
        }
        if (value == net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR) return "ARMOR";
        if (value == net.minecraft.world.level.storage.loot.LootContext.EntityTarget.ATTACKER) return "KILLER";
        return value.name();
    }

    public static boolean post(IEventBus bus, Event event) {
        bus.post(event);
        return event instanceof ICancellableEvent cancellable && cancellable.isCanceled();
    }

    /** Forge's SKIP_ENTITY ignores an entity collision; a block hit keeps its normal handling and existing cancellation. */
    public static void skipProjectileEntityImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult().getType() == net.minecraft.world.phys.HitResult.Type.ENTITY) event.setCanceled(true);
    }

    /** 1.20.1's {@code ServerPlayer.awardRecipesByKey(ResourceLocation[])} (unlocks recipes by id) takes a list in 1.21.1. */
    public static void awardRecipesByKey(net.minecraft.server.level.ServerPlayer player, net.minecraft.resources.ResourceLocation[] ids) {
        player.awardRecipesByKey(java.util.List.of(ids));
    }

    /** {@code new CompoundIngredient(list) {}} (an anonymous subclass that opened the constructor): NeoForge's final class through its factory. */
    public static net.minecraft.world.item.crafting.Ingredient compoundIngredient(java.util.List<net.minecraft.world.item.crafting.Ingredient> children) {
        return net.neoforged.neoforge.common.crafting.CompoundIngredient.of(children.toArray(new net.minecraft.world.item.crafting.Ingredient[0]));
    }

    /**
     * Palladium 4.5.x's addon-pack folder is a child of the game directory. Minecraft
     * 1.21.1 requires the repository's symlink validator explicitly; use the same
     * allowed_symlinks.txt policy as the game's own pack discovery.
     */
    public static net.minecraft.server.packs.repository.FolderRepositorySource folderRepositorySource(
            java.nio.file.Path folder,
            net.minecraft.server.packs.PackType packType,
            net.minecraft.server.packs.repository.PackSource packSource) {
        java.nio.file.Path gameDirectory = folder.getParent();
        if (gameDirectory == null) {
            throw new IllegalArgumentException("Palladium addon-pack directory has no game-directory parent: " + folder);
        }
        net.minecraft.world.level.validation.DirectoryValidator validator =
                net.minecraft.world.level.storage.LevelStorageSource.parseValidator(
                        gameDirectory.resolve("allowed_symlinks.txt"));
        return new net.minecraft.server.packs.repository.FolderRepositorySource(
                folder, packType, packSource, validator);
    }

    
    /**
     * Minecraft 1.21.1 uses resource-pack format 34 and data-pack format 48.
     * Keep Palladium's generated pack.mcmeta accurate for the PackType being loaded.
     */
    public static int packFormat(net.minecraft.server.packs.PackType packType) {
        if (packType == null) {
            throw new IllegalArgumentException("Palladium addon-pack type must not be null");
        }
        return packFormat(packType.name());
    }

    /** Palladium extends PackType with ADDON; its pack.mcmeta pack_format follows the resource-pack format. */
    static int packFormat(String packTypeName) {
        return switch (packTypeName) {
            case "CLIENT_RESOURCES", "ADDON" -> 34;
            case "SERVER_DATA" -> 48;
            default -> throw new IllegalArgumentException("Unsupported Palladium addon-pack type: " + packTypeName);
        };
    }

}
