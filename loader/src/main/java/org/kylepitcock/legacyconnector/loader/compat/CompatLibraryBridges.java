package org.kylepitcock.legacyconnector.loader.compat;

import java.util.List;
import org.kylepitcock.legacyconnector.loader.LibraryBridges.Bridge;

/**
 * Library bridges for one specific mod. They live here, not in the core bridge table, so the core stays free of mod names
 * (tools/dev/check_mod_specific.py); {@code LibraryBridges.KNOWN} includes this list. Each entry is labelled and easy to remove.
 */
public final class CompatLibraryBridges {
    private CompatLibraryBridges() {}

    public static final List<Bridge> BRIDGES = java.util.stream.Stream.concat(java.util.stream.Stream.of(
            // Avaritiaddons (1.12.2) extreme crafting is mapped to the native Re:Avaritia recipes and content.
            new Bridge("avaritia", "morph/avaritia/", "avaritia", "avaritia1122"),
            // Better Questing (1.7.10 and 1.12.2): with FTB Quests installed the legacy jar (and its bq_standard expansion) is not loaded and its
            // book is converted to FTB Quests at server start (runtime compat/betterquesting). The API root names no real package: the layer
            // provides no Better Questing API, so add-ons that call it are not supported with the bridge on.
            new Bridge("betterquesting", "betterquesting/__bridged__/", "ftbquests", "betterquesting"),
            // Hardcore Questing Mode (1.7.10, mod id HardcoreQuesting): same scheme, its config/hqm book is converted at server start
            // (runtime compat/hqm). Toggle bridges.hqm.enabled.
            new Bridge("HardcoreQuesting", "hardcorequesting/__bridged__/", "ftbquests", "hqm")),
            // MineTweaker 3 (1.7.10, mod id MineTweaker3): the add-on API (actions, ingredients, stacks, commands) runs on native
            // CraftTweaker; the MineTweaker3 jar itself is not loaded while CraftTweaker is installed. Exact classes only: every
            // class listed here exists in the 1.7.10 shim (legacyconnector/v1_7_10/minetweaker), the rest of the API is not bridged.
            java.util.stream.Stream.of(
                    "IUndoableAction", "IBracketHandler", "IRecipeRemover", "MineTweakerAPI", "MineTweakerImplementationAPI",
                    "api/item/IIngredient", "api/item/IItemStack", "api/item/IItemTransformer", "api/item/IItemCondition",
                    "api/item/IItemDefinition", "api/item/IngredientAny", "api/item/IngredientOr", "api/item/IngredientStack",
                    "api/item/WeightedItemStack", "api/liquid/ILiquidStack", "api/liquid/ILiquidDefinition",
                    "api/oredict/IOreDict", "api/oredict/IOreDictEntry", "api/player/IPlayer", "api/chat/IChatMessage",
                    "api/server/ICommandFunction", "api/server/ICommandValidator", "api/server/ICommandTabCompletion",
                    "api/server/IServer", "api/minecraft/MineTweakerMC", "util/IEventHandler", "api/event/IEventHandle", "mc1710/item/MCItemStack", "mc1710/liquid/MCLiquidStack")
                    .map(c -> new Bridge("MineTweaker3", "minetweaker/" + c, "crafttweaker", "minetweaker1710"))).toList();
}
