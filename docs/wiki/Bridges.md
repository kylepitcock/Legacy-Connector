# Bridges

Library bridges and engine bridges. Back to [Home](Home.md); see also [Architecture](Architecture.md).

## Outdated dependencies

Libraries that were never updated are replaced by their modern equivalent instead of being loaded, when that mod is
installed (the same idea as Connector Extras bridging Trinkets to Curios):

| Legacy library | Modern replacement | Status |
|---|---|---|
| Baubles 1.0 (`baubles.api`) | [Curios](https://www.curseforge.com/minecraft/mc-mods/curios) | Baubles is skipped; `IBauble` items become curios in the ring/necklace/belt slots; `BaublesApi.getBaubles` reads the Curios slots. |
| NotEnoughItems (`codechicken.nei`) | [JEI](https://www.curseforge.com/minecraft/mc-mods/jei) | NEI is skipped; mods' `NEI*Config` plugins run; each legacy recipe handler becomes a JEI category drawn by the handler itself ([details](#nei--jei-recipe-categories)); NEI-hidden items are hidden in JEI. NEI always came with CodeChickenLib, so without a 1.7.10 CodeChickenLib jar its API (`codechicken.lib`: `GuiDraw`, `Rectangle4i`, ...) is bridged too (a modern CodeChickenLib in the pack does not count); NEI's GUI hooks (`INEIGuiHandler`, `INEIGuiAdapter`, `API.registerNEIGuiHandler`) are accepted and ignored, as JEI lays out its own panel. |
| JEI 4 (`mezz.jei.api`, 1.12.2 only) | [JEI](https://www.curseforge.com/minecraft/mc-mods/jei) | A JEI 1.12.2 jar is skipped; `@JEIPlugin` plugins run on the modern JEI and each legacy category becomes a modern one drawn by the category itself ([details](#jei-112--jei-recipe-categories)). |
| Waila / HWYLA (`mcp.mobius.waila`) | [Jade](https://www.curseforge.com/minecraft/mc-mods/jade) | Waila is skipped; legacy head/body/tail/stack providers show their lines in Jade and NBT providers sync server data to the client ([per version](#waila-and-nei-per-legacy-version)). |
| CraftTweaker 4 (1.12.2) | CraftTweaker for NeoForge 1.21.1 | Native `/ct` runs subcommands and completions registered through `CTChatCommand.registerCommand`. The bridge also supports item-stack conversions, ore ingredients and validated actions. |
| Better Questing 3 quest state (1.12.2) | FTB Quests and FTB Teams on 1.21.1 | Addons can resolve migrated quest IDs, read prerequisites, and query or change their player’s team progress and reward claims. See [Migrated quest state](#migrated-quest-state). |
| Patchouli 1.12 (`vazkii.patchouli.api`, 1.12.2 only) | [Patchouli](https://modrinth.com/mod/patchouli) | The legacy Patchouli is skipped; legacy mods' books are shown by the modern one ([details](#patchouli-books)). |
| CoFH RF API (`cofh.api.energy` 1.6.4/1.7.10, shaded by most tech mods; Redstone Flux `cofh.redstoneflux` 1.12.2, a separate mod) | NeoForge Energy capability (built in) | Always on: RF tiles and items expose `IEnergyStorage` (1 RF = 1 FE), so modern cables and machines connect. The API is re-implemented in the shim of each version, so the Redstone Flux library jar is not loaded either (`bridges.cofhEnergy.enabled=false` loads it). See [Energy per version](#energy-per-version). |
| MixinBooter 1.12.2 (`zone.rong.mixinbooter`) | NeoForge’s Mixin runtime | The shim exposes early and late loader interfaces, the configuration context and the hijacker API. Legacy Connector selects mixin resources during translation. MixinBooter’s dynamic queue and hijacking callbacks are not executed by that selector. |
| GTNH Mixins API (`com.gtnewhorizon.gtnhmixins`: `IEarlyMixinLoader`, `ILateMixinLoader`, `LateMixin`, the `IMixins`/`ITransformers` catalogues and their builders; 90+ GTNH mods implement it) | none (the library is an engine mod, never loaded) | Always on (`bridges.gtnhmixins.enabled=false` leaves the references unresolved): the API lives in the 1.7.10 shim so the mods link and load; the layer does not apply their 1.7.10 mixins, so the catalogues only report which classes apply. |
| Tinkers' Construct add-ons (1.12.2) | [Modern Foundry](https://www.curseforge.com/minecraft/mc-mods/modern-foundry) or [Neo Tinkers'](https://www.curseforge.com/minecraft/mc-mods/neotinkers) | Add-ons' Tinkers API calls (`TinkerFluids`, materials, the client render API) are bound to the installed mod's equivalents; the original Tinkers API classes come from the 1.12.2 Tinkers' Construct jar in `mods/1.12.2/api/`. If that jar is found anywhere in `mods` while Modern Foundry or Neo Tinkers' is installed, it is not loaded as a mod: Legacy Connector moves it to `mods/1.12.2/api/` (kept if a copy is already there) and maps the `tconstruct` id to `modernfoundry` (`mods.alias.tconstruct` overrides it) ([setup](#original-1122-apis-alongside-a-native-replacement)). Materials added through the old material registry still need their own integration. |
| MixinBooter API (1.12.2: `zone.rong.mixinbooter`) | **NeoForge's Mixin** | Coremods that enqueue mixins through MixinBooter run on the mixin engine NeoForge already has; the MixinBooter jar is not loaded |
| CraftTweaker 1.12 API (`crafttweaker.api`) | **CraftTweaker** (native) | Legacy add-on commands run in the native command tree; legacy ingredients and item stacks convert to native ones, and legacy actions go through native CraftTweaker |
| Thaumcraft 6 API (1.12.2) | **Thaumaturge** | TC6 addons link against a local TC6 API backed by the native mod (aspects, recipes, ancient stone and tile stairs) |
| Better Questing quests (1.7.10, 1.12.2) | **FTB Quests / FTB Teams** | Automatic with FTB Quests installed: the legacy jar is not loaded and `config/betterquesting/DefaultQuests.json` is converted at server start ([details](#better-questing-automatic-conversion)). The offline tools in `tools/compat/betterquesting` remain the reference and import saved progress |
| Hardcore Questing Mode quests (1.7.10) | **FTB Quests** | Automatic with FTB Quests installed: the legacy jar is not loaded and `config/hqm/quests.hqm` is converted at server start ([details](#hardcore-questing-mode-automatic-conversion)) |
| Avaritiaddons extreme crafting (1.12.2) | **Re:Avaritia** | Extreme crafting recipes and content map to the native mod's |
| MineTweaker 3 API (1.7.10, `minetweaker.*`) | **CraftTweaker** (native) | The MineTweaker 3 jar is not loaded while CraftTweaker is installed; add-ons' actions run through native CraftTweaker, ingredients and stacks convert, add-on commands appear under `/ct`. ZenScript is not run: native scripts use CraftTweaker's own language |
| Thaumcraft 4 API (1.7.10, `thaumcraft.api`) | **Thaumaturge** | Optional provider mod built from your own Thaumcraft 4 jar (`examples/thaumaturge-tc4-api`): aspect queries and warp map to Thaumaturge, wand vis and the rest are logged as unmapped |
| Tinkers' Construct 1.7.10 add-on registrations (materials, smeltery, casting, alloys, fuels, part items) | **Modern Foundry** or **Neo Tinkers'** | The old mod is not run; what its add-ons register is written as data for the installed mod (details in the 1.7.10 table below) |

| IC2 EU, BuildCraft MJ, Forge fluids, `IInventory` | NeoForge Energy / Fluid / Item capabilities (built in) | Always on: legacy tiles and items are capabilities by default (EU at `energy.fePerEu` = 4 FE, MJ at `energy.fePerMj` = 10 FE; `.in`/`.out` suffixes set each direction, 0 turns it off, see [Configuration](Configuration.md)). Details in [Addon-API](Addon-API.md#capabilities). |

Without the modern mod, the legacy library is translated and loaded as usual (except the RF API, which needs none).

Mods that only make sense on 1.7.10's engine or launcher (performance/bug-fix patches such as FastCraft or Hodgepodge,
ID extenders, LWJGL 3 ports) are not loaded; client mods (JourneyMap, Inventory Tweaks, ...) are;
`legacyconnector-report.txt` says why.

New bridges are declared in `loader/.../LibraryBridges.java` (bridges for one specific mod, such as Avaritiaddons, in `loader/.../compat/CompatLibraryBridges.java`, which the table includes) and implemented under the shim namespace.

## 1.7.10 native-successor bridges

The same idea as the 1.12.2 bridges: when the modern successor is installed, the API of the legacy mod that other legacy mods call is backed by the
native mod, and data with a native format is converted. Link probe with the real jars (`checkLegacyMod`): CraftTweaker 3.0.13 (replaced by the bridge) with ModTweaker2 0.9.6
links with 0 unresolved references and no synthesized classes.

| Legacy mod | Native mod | What is bridged | Not bridged / unverified |
|---|---|---|---|
| MineTweaker 3 (`minetweaker.*`, mod id `MineTweaker3`) | CraftTweaker | `MineTweakerAPI.apply(IUndoableAction)` goes through CraftTweaker's action pipeline (outside a script run it applies directly, as the 1.12.2 bridge does); `IIngredient`, `IItemStack`, `IOreDictEntry`, `ILiquidStack`, `IngredientAny/Or/Stack`, `WeightedItemStack`, `MineTweakerMC` conversions in both directions; `MineTweakerAPI.server.addCommand/addMineTweakerCommand` and `MineTweakerImplementationAPI.addMineTweakerCommand` attach add-on commands as children of `/ct` (never replacing a native child); `registerClass`, `registerBracketHandler` and `registerRemover` are accepted and logged. The MineTweaker3 jar is skipped while CraftTweaker is installed. Toggle `bridges.minetweaker1710.enabled`. Code: shim `legacyconnector/v1_7_10/minetweaker`, runtime `compat/minetweaker/MineTweakerHost1710`, loader entries in `CompatLibraryBridges`. | ZenScript is not executed: MineTweaker 3 scripts (`recipes.addShaped`, `mods.*` bindings of ModTweaker2) are not translated to CraftTweaker 21's language, so those add-ons' script bindings do nothing; NBT `IData` accessors, `IBlock`, world and recipe-manager APIs are absent. Not run in a game. |
| Thaumcraft 4 (`thaumcraft.api`) | Thaumaturge | Provider mod `examples/thaumaturge-tc4-api` (standalone build, API classes taken from your own TC4 jar): `getObjectAspects`/`generateTags` read Thaumaturge's item aspect index, warp calls map to `WarpHelper`, research keys resolve through `Tc4ResearchKeys` (unit tested). It stands down when a real Thaumcraft 4 provides the API. Toggle `bridges.thaumcraft1710.enabled`. | Wand vis, `generateVisEffect`, the crafting grid helper and discovered-aspect lists are logged as unmapped; addon recipes and research registered in TC4's own lists are not given to Thaumaturge. Not compiled (no Thaumaturge jar was available) and not run. |
| Tinkers' Construct 1.7.10 | [Modern Foundry](https://www.curseforge.com/minecraft/mc-mods/modern-foundry) or [Neo Tinkers'](https://www.curseforge.com/minecraft/mc-mods/neotinkers) | The old mod is not run: no blocks, items or recipes of its own. Its classes stay available to add-ons, and the materials, melting, casting, alloys, fuels and material items that add-ons register through them are written as data for the installed mod. Add-ons that need the old mod's own items or blocks will not work. `bridges.tconstruct1710.enabled=false` turns the data export off. |

## Better Questing automatic conversion

With FTB Quests installed (bridge `betterquesting`, toggle `bridges.betterquesting.enabled`), the legacy Better Questing jar (and its bq_standard expansion) is not loaded. At server start, before FTB Quests loads its book, `compat/betterquesting/QuestBookBridge` converts `config/betterquesting/DefaultQuests.json` (format 2.0.0) into `config/ftbquests/quests` (chapters, `lang/en_us.snbt`) and, when needed, `kubejs/startup_scripts/legacyconnector_bq_task_groups.js` (OR task groups, ore-dictionary and dependency-only tasks, the same script as the offline tool). It is a Java port of `tools/compat/betterquesting/convert.py`; object IDs and slot layout are identical.

- Items resolve through the layer's registries at runtime: numeric 1.7.10 IDs (`id:2`), 1.7.10 names and 1.12.2 names. Stacks with NBT, wildcard damage and unknown IDs are unresolved: the task becomes a custom task and the reward a non-claimable placeholder, listed in `config/legacyconnector/betterquesting-unresolved.tsv`. Ore-dictionary tasks need the 1.7.10 ore dictionary (1.12.2 books keep them as custom tasks). Only overworld, nether and end location tasks map; other dimensions are gap rows. Unsupported task and reward types degrade the same way instead of aborting.
- Idempotent: `config/legacyconnector/betterquesting-conversion.json` records a hash of the source book and of every written file. An unchanged source does nothing; a changed source is converted again only if the written files are untouched. If you edited them, or quest files exist that the layer did not write, they are left alone and the new conversion is staged under `config/legacyconnector/betterquesting-staged/`.
- Saved progress (`QuestProgress.json`) and party data are not imported: that needs the legacy-player to FTB-team routing only the pack author knows (`tools/compat/betterquesting/import_progress.py`). Addons that call the Better Questing API are not supported while the bridge is on.
- Verified: unit tests with synthetic books (`QuestBookBridgeTest`) and every JSON field name the converter writes exists in the FTB Quests 2101.1.39 classes. Not verified in a running game: that FTB Quests loads the written book, and event ordering against FTB Quests' own load.

## Hardcore Questing Mode automatic conversion

With FTB Quests installed (bridge `HardcoreQuesting`, toggle `bridges.hqm.enabled`), the legacy Hardcore Questing Mode jar is not loaded (its blocks, items and the quest book item are gone; FTB Quests' book replaces it). At server start, before FTB Quests loads its book, `compat/hqm/HqmBridge` reads `config/hqm/quests.hqm` (HQM 4.x bit stream, file versions 17 to 22, `HqmBinaryReader`; when that file is absent, the JSON sets in `config/hqm/QuestFiles`, `HqmJsonReader`) and `HqmConverter` writes `config/ftbquests/quests/chapters/hqm_<set>.snbt` and `lang/en_us.snbt`. The ID scheme and file shapes are those of the Better Questing converter, and the same idempotence rules apply (`config/legacyconnector/hqm-conversion.json`; an edited or foreign book is left alone and the new conversion is staged in `config/legacyconnector/hqm-staged/`). With FTB Quests absent or `bridges.hqm.enabled=false` nothing here runs and HQM loads as a legacy mod.

| HQM | FTB Quests |
|---|---|
| quest set | chapter (`hqm_<n>`), description as subtitle |
| quest | quest at the same position (1 unit = 20 HQM pixels), big icon = size 1.5, icon, description, prerequisites as dependencies, "parents required" as `min_required_dependencies`, repeat as `repeat_cooldown` |
| detect, consume, consume QDS, craft items | one `item` task per required stack (consume sets `consume_items`; craft is approximated as holding the item; NBT is dropped, matching is by item type) or a `fluid` task |
| kill mobs | one `kill` task per mob (vanilla 1.7.10 mob names and modded `namespace.Name` ids that resolve to a registered entity) |
| location | one `location` task per place, a box of the radius (overworld, nether and end only) |
| death | `stat` task `minecraft:deaths` |
| rewards | `item` rewards; the reward choice list becomes a `choice` reward |
| reputations, reputation tasks, reputation rewards, quest triggers, option links, bags | not mapped: a custom task or a non-claimable placeholder reward and a row in `config/legacyconnector/hqm-unresolved.tsv` |

HQM runs the tasks of a quest in order; FTB Quests completes them in any order. Saved progress (`HardcoreQuesting/players.dat` in the world) is not imported: it is keyed by player name and team, which would need routing to FTB teams the converter cannot know. Items resolve through the layer's 1.7.10 registries at runtime; stacks that do not resolve become a custom task or a placeholder reward. Verified: unit tests with a synthetic bit-stream book (`HqmBridgeTest`) and the real quest book of a modpack parse and convert (226 quests, 8 sets); FTB Quests field names were checked against the 2101.1.39 classes. Not verified in a running game: that FTB Quests loads the written book, item resolution against real registries, and the event ordering against FTB Quests' own load.

## Migrated quest state

In a converted FTB book, reserve the long ID `0x0002000000000000 + legacyId` for each original, nonnegative Better Questing quest ID. For example, legacy ID 42 becomes `000200000000002A`. Other FTB IDs remain available for native content. The Java bridge exposes the reserved quests through `QuestingAPI.getAPI(ApiReference.QUEST_DB)`, including lookup by ID, sorted bulk lookup, prerequisites, unlocks, completion, and reward claims. Server-side setters record progress in the current member's FTB team. The native reward definition determines whether each claim belongs to one player or the whole team.

Pack authors must convert the book, its task and reward definitions, and historical team data separately. Addons that create custom factories, edit the legacy database or draw Better Questing screens require an implementation for the native book. The original Better Questing jar takes precedence when present. Set `bridges.betterquesting1122.enabled=false` to disable the migrated state bridge for a pack.

## Original 1.12.2 APIs alongside a native replacement

When an addon needs original Java classes that a native mod no longer ships, place a personal copy of the original Forge jar in `mods/1.12.2/api/`. If the native mod has a different ID, set `mods.alias.<legacy-id>=<native-id>` in `config/legacyconnector.properties`. The native provider must be installed and side-by-side libraries enabled. Keep the original jar out of the regular mod folders.

Legacy Connector extracts the classes under each original mod entry point's package into a local library. It relocates those classes and their 1.12.2 callers together. The native mod owns its original packages, resources and lifecycle. The extracted library contains no original resources, service registrations, automatic subscribers or configuration registrations. APIs that rely on the old mod's startup callbacks or register data in an old registry still need an adapter. For example, an original Mantle jar supplies Pulsar classes to Natura beside modern Mantle, while Tinkers material addons need a separate integration with the native material registry. The original Tinkers' Construct API is built on the original Mantle's classes (`CreativeTab`, `RecipeMatchRegistry`), which a modern Mantle does not have: with Neo Tinkers' and Neo Mantle installed, put the 1.12.2 Mantle jar into `mods/1.12.2/api/` next to the Tinkers' jar (a 1.12.2 Mantle found in `mods` is moved there too, and the log warns when it is missing), or TAIGA and similar addons fail with `NoClassDefFoundError: slimeknights.mantle...`.

## Library decision order

A legacy library (any jar other legacy mods depend on) can clash with a native NeoForge 1.21.1 jar of the same mod id or with another legacy
version's copy. For every version the layer decides, in this order:

1. **Native bridge**: the library is re-implemented in the shim on top of the modern mod (Baubles to Curios, Waila to Jade, NEI to JEI, RF to NeoForge energy), or
   it is a 1.20.1 library of `libraries.tsv` whose native build is API compatible (Architectury, Curios, GeckoLib, Patchouli, Cloth Config, Resourceful Lib,
   Jade, ...): the legacy jar is skipped and its dependents link against the native build. Report: `native bridge: replaced by <id>`.
2. **Side by side** (`experimental.sideBySideLibraries`, default on): when the native API cannot be bridged (rows marked `sideBySide` in `libraries.tsv`,
   Citadel is the first) or another legacy version holds the same mod id (CodeChickenLib for 1.7.10 and 1.12.2), the legacy copy runs as an isolated unit next to
   the other one. Report: `side-by-side: citadel loads as citadel_l1201 next to its other copy ..., packages [...] relocated under ...`.
3. **Skipped** with a report line (switch off, `exclude`, no packages to isolate, or the older rule "another file holds the same mod in a newer version" within one version).

An isolated unit has: a distinct FML mod id `<id>_l<version>` (mods.toml `modId`, `[[dependencies.<id>]]` headers, `@Mod` value, `@Mod.EventBusSubscriber(modid)`,
the dependents' dependency entries and `ModList.isLoaded("<id>")` calls); its Java packages relocated under `legacyconnector_relocated/sbs_<version>/` in the library
and in every mod of the same legacy version (class references, descriptors, annotation and string constants such as `Class.forName` and mixin targets, `META-INF/services`
files and their contents, access transformers, mixin config `package`/`plugin`); renamed mixin configs (`x_l1201.mixins.json`); and a unique translated jar name,
so module names never clash. Registry namespaces and `assets`/`data` stay the library's own (`citadel:` ids resolve for the dependents); a library that registers the
same ids as its native build would clash at registration, which is the open limit of the policy. Older versions (1.4.7 to 1.12.2) already relocate packages shared
with modern mods or another version through `CrossVersionPackages`; the unit adds the id isolation there. Per-library overrides: `experimental.sideBySideLibraries.include`/`.exclude`.
Implementation: `loader/.../SideBySide.java` (plan, relocation), `SideBySidePlanner.java` (decision), `Forge1201Transformer` (1.20.1 application).

## Waila and NEI per legacy version

The bridged package roots are the same on every version (`mcp/mobius/waila/`, `codechicken/nei/`, `codechicken/lib/`, `baubles/`); a bridge
is on for a pack when Jade/JEI/Curios is installed and `bridges.<waila|nei|baubles>.enabled` is not `false` in `config/legacyconnector.properties`.

| Legacy version | Waila -> Jade | NEI -> JEI | Baubles -> Curios |
|---|---|---|---|
| 1.7.10 | `IMC "Waila" "register"` callbacks; head, body, tail and stack providers; NBT providers (server data synced through Jade); `TipList` as the tooltip list | recipe handlers, hidden items, catalysts (see below) | `baubles.api` |
| 1.6.4, 1.5.2, 1.4.7 | the 1.7.10 shim, plus `registerXProvider(provider, blockId)` by numeric id (`facade/.../IWailaRegistrar`) | the 1.7.10 shim plus the 1.6.4 `API.hideItem(int)` facade | resolved to the 1.7.10 shim when a mod uses it (no Baubles API existed on CurseForge before 1.7.10; no 1.4.7 / 1.5.2 / 1.6.4 mod of the test sets uses it) |
| 1.12.2 | `@WailaPlugin` / `IWailaPlugin.register(IWailaRegistrar)` (HWYLA 1.8 API incl. `ModuleRegistrar`, `ConfigHandler`, `ITaggedList`), block and entity providers, NBT providers | `IConfigureNEI` + `API.hideItem` (items hidden in JEI); recipe handlers do not exist on 1.12 NEI | capability API |

Multipart (FMP) providers, block decorators and custom tooltip renderers are accepted and ignored.

## Bridges at a glance

Two kinds of bridge exist. *Library bridges* replace an outdated legacy library by its modern equivalent (the table
above); *engine bridges* map a legacy system onto the 1.21 one it corresponds to. Status for 1.7.10:

**Implemented**

| Bridge | Legacy side | Modern side |
|---|---|---|
| Baubles → Curios | `baubles.api` | Curios slots |
| NEI → JEI | `codechicken.nei` | JEI categories and hidden items |
| JEI 1.12 → JEI | `mezz.jei.api` (1.12.2) | JEI categories, catalysts, click areas, hidden items |
| Waila → Jade | `mcp.mobius.waila.api` | Jade tooltips |
| Patchouli 1.12 → Patchouli | `vazkii.patchouli.api` | books, multiblocks, custom components ([details](#patchouli-books)) |
| CoFH RF → NeoForge Energy | `cofh.api.energy` | `IEnergyStorage` (1 RF = 1 FE) |
| Blocks and tile entities | `Block`, `TileEntity`, metadata | registered blocks and block entities, one per legacy block plus one per block subtype that has an item ([flattening](#block-subtypes-flattening)) |
| Items and ItemStacks | `Item`, `ItemStack` damage/NBT | one item per metadata subtype, `CUSTOM_DATA` NBT |
| Recipes and smelting | `GameRegistry` / `CraftingManager` / `OreDictionary`, custom `IRecipe` classes (IC2, AE2, Blood Magic, Witchery ...) | data-pack recipes, tags; a custom recipe is a `legacyconnector:legacy_recipe` that matches and crafts through the legacy object |
| Entities | `Entity`, spawn/save/load, mob AI | entity types, spawns, saving |
| Fluids | Forge `Fluid` / containers, fluid blocks, buckets | fluid types; 1.12.2: source/flowing fluids held by the fluid blocks and buckets ([details](#1122-fluids)) |
| Villagers | `VillagerRegistry` ids, skins, trade handlers, village creation handlers | `minecraft:villager_<id>` professions (a vanilla villager with another job, so Jade names its mod "Minecraft"; named after the mod's skin file, e.g. "Wizard"), trades, clothes layer; some new unemployed villagers take a legacy profession; legacy village buildings are elements of the vanilla village house pools with their 1.7.10 share (see [World generation](World-Generation.md)) |
| GUIs and containers | `GuiHandler`, `Container` | menus and screens |
| Networking | FML `SimpleNetworkWrapper` / channels | NeoForge payloads |
| Commands | `ICommand`, server command manager | Brigadier |
| Dimension physics | `WorldProvider` gravity, fall damage and sound attenuation (Galacticraft's `IGalacticraftWorldProvider`) | gravity attribute, fall damage multiplier, client sound volume per dimension |
| Chest loot | `ChestGenHooks.addItem` for dungeon, mineshaft, pyramid, stronghold, village and bonus chests | an extra pool on the matching vanilla chest loot table; chests that legacy structures fill from one of these categories get the matching modern loot table instead, so the pack's loot (and modern mods' loot modifiers) applies |
| Fishing loot | `FishingHooks` fish, junk and treasure entries (MineFactoryReloaded's junk) | a global loot modifier swaps a catch of the same category for a mod entry with its 1.7.10 weight share |
| Brewing | `Item.getPotionEffect` ingredients, `PotionHelper` potion values and requirements | one brewing recipe running 1.7.10's potion values: mod ingredients and mod-effect potions brew as in 1.7.10 (redstone, glowstone, gunpowder apply), vanilla potions stay vanilla, water breathing (pufferfish) is back |
| Biomes, world types, mod dimensions | `BiomeGenBase`, `GenLayer`, `WorldProvider` | data-driven biomes placed by climate (a TerraBlender region), legacy world types as their own biome source, `legacyconnector:dim_<id>` |
| World generation | `IWorldGenerator`, decorators | one placed feature per legacy generator (`<mod>:legacy_worldgen/<generator>`) and one per generator for the layer below y=0 (`<mod>:legacy_worldgen_deep/<generator>`), added by biome modifiers |
| Events | Forge/FML event buses | NeoForge event bus |
| Sounds, potions, creative tabs | `SoundHandler`, `Potion`, `CreativeTabs` | sound events ([details](#sounds)), effects, tabs |
| Stats and achievements | `StatList`, `AchievementList`, `StatBase.addStat` | general stats count in their modern counterparts, mod stats become custom stats named after their legacy key (OpenBlocks' bricks dropped); the stat file reads them back |
| Translations | `.lang` files, `LanguageRegistry`, `StatCollector`/`StringTranslate`/`I18n`, vanilla 1.7.10 keys (`tile.stone.name`) | converted `lang/<code>.json` files, a generated lang file, and legacy keys resolved on a miss of the modern language ([translations](#translations)) |
| Coremods that patch mods | `IClassTransformer` plugins | applied to mod classes before translation |
| Java 8 → 21 | reflection hacks, removed JDK classes | `ReflectionCompat`, `ResourceCompat`, JDK stand-ins |
| API drift between mods | a library method whose return type changed | relinked to the installed signature |

**In progress / partial**

| Bridge | State |
|---|---|
| Entity rendering, armour and held items | bridged (including the player renderer and its `RenderPlayerEvent`s, creeper and large chest models, flame and breaking particles), not verified in game for every mod |
| Block rendering (`ISimpleBlockRenderingHandler`, TESRs) | Handlers draw in the world (Tinkers' tables, AE2, AgriCraft crops), renderers can bind vanilla textures by their 1.7.10 names, blocks that colour themselves (leaves, grass, `colorMultiplier`) are biome tinted; a single-colour handler quad on a block face has 1.7.10's face shade divided out and gets modern shading and ambient occlusion (tinted blocks, OpenBlocks' elevators), other single colours get AO; per-vertex colour is still missing, some handlers (Tinkers' drying rack, barricades) still draw nothing |
| Dimension sky/fog/clouds | Implemented (see *Mod dimensions*); Twilight Forest's fog and Galacticraft's planets work, but the skies of other mods' dimensions are not all verified |
| Portal placement | Twilight Forest's portal works; other mods' portals are not verified |
| Coremods that patch Minecraft itself | 1.7.10, experimental: the hooks their transformers insert into the original classes are listed at translation time (`CoremodHookScan`, needs the 1.7.10 client jar) and called from the matching modern places (`CoremodSites`); places without a modern counterpart yet do nothing ([Coremods](Coremods.md); 1.12.2 and the pre-1.7 versions are replayed too). Without the jar: DragonAPI's recipe list and smelting hook and Fisk's hooks are handled one by one |
| Mods built for a different version of another mod | only return-type drift is relinked (Binnie's mods against Forestry 4.2.16 still fail) |
| 1.12.2 | alpha: most of the API mods use is implemented on both sides; see the status table and issue #64 |
| 1.20.1, 1.16.5, 1.2.5 bridges | planned, in that order |

## CraftTweaker 4 scripts and LootTweaker

Legacy recipe callbacks can exchange items through `CraftTweakerMC.getItemStack` and `getIItemStack`. A Java
adapter can pass a CraftTweaker 21 stack's `getInternal()` to the shim's `CraftTweakerMC.fromModern` and wrap
`CraftTweakerMC.toModern(legacyStack)` with native `IItemStack.of`. This preserves native components when a
legacy add-on changes stack count or damage. Ore entries retain their dictionary name and can expose their item alternatives.

`CraftTweakerAPI.apply(IAction)` delegates to CraftTweaker 21 during a native script run. Calls from a Forge
lifecycle callback validate and run synchronously, as in 1.12.2. A rejected action logs `describeInvalid()`.
A dedicated-server check exercised Universal Tweaks' Thermal Expansion fertilizer conversion, AbyssalCraft
Integration's stack and ore conversions, and valid and rejected actions in both execution contexts.

Packs using the original `CraftTweakerAPI.registerClass`, `GlobalRegistry` or ZenScript compiler extensions can
run the original 1.12.2 compiler beside CraftTweaker 21. Keep the native CraftTweaker jar in `mods/`, place the
original CraftTweaker 4 jar in `mods/1.12.2/`, and set `bridges.crafttweaker1122.enabled=false` in
`config/legacyconnector.properties`. The original compiler runs its own lifecycle and loads the original add-on
registrations. It reads `legacy-scripts/1.12.2/` and writes `crafttweaker.log` in the game directory. Native
CraftTweaker reads `scripts/` and reports results in `logs/crafttweaker.log`. Activate each recipe in one folder
to avoid applying it twice. A pack running only the original mod continues to use its usual script directory.

A dedicated server with CraftTweaker 4.1.20.711 and 21.0.38 loaded ZenUtils 1.27.2, LootTweaker 0.4.1,
AbyssalCraft Integration 1.11.3, InWorldCrafting 1.2.0 and ContentTweaker 4.10.0 through their legacy lifecycles.
A 1.12 script resolved the iron-ingot bracket while a separate 1.21 script executed in the same run. Loot table
changes still require a drop test against the host loot pipeline.

In the 1.12.2 Forge shim, the network holder accepts a custom `NetworkChecker` and forwards compatibility queries,
including the remote mod versions and side. A dedicated-server test exercised LootTweaker's responses to matching,
absent and incompatible versions. The modern login protocol does not exchange the old Forge mod/version map.

## Patchouli books

With the modern Patchouli (NeoForge 1.21.1) installed, 1.12.2 mods' Patchouli books work through it and the 1.12 Patchouli jar is skipped
(`bridges.patchouli.enabled = false` loads the 1.12 jar instead; without the modern mod it loads as usual).

* **API** (`legacyconnector/v1_12_2/vazkii/patchouli/api`, implementation in `compat/patchouli`): `PatchouliAPI.instance` with `getBookStack`,
  `openBookGUI`, `setConfigFlag`/`getConfigFlag`, `registerMultiblock`/`getMultiblock`/`makeMultiblock`, the state matcher factories (1.12
  `IBlockState` and `Block` arguments become modern states), `registerTemplateAsBuiltin`, `serializeItemStack`/`deserializeItemStack` and
  the ingredient variants. Multiblocks and matchers are built when first used and registered with Patchouli once every mod's blocks exist
  (1.12 mods build them in preInit). `ICustomComponent` and `IComponentProcessor` implementations are also modern ones, so the class names in
  a book's json work; `@VariableHolder` string fields are filled from the page variables. The `BookEvent` classes exist but are not posted yet.
  Classes mods use that are not API (`vazkii.patchouli.client...`, `common...`) are not provided.
* **Books as resources.** 1.12 mods keep books in `assets/<mod>/patchouli_books/<book>/` (`book.json`, `<lang>/{categories,entries,templates}`).
  The modern Patchouli (1.20+) finds books by scanning each mod jar for `data/<mod>/patchouli_books/<book>/book.json` and requires
  `use_resource_pack: true`, with the contents in the resource packs (`assets/`), as in 1.12. So the loader writes the converted `book.json`
  into the translated jar's data folder (`PatchouliBookJson`, no registries needed) and stages the original folder under
  `legacyconnector_legacy/` (the originals stay in assets for the 1.12 Patchouli); the runtime writes the converted contents to the generated
  client resource pack when it is built (`PatchouliBooks`, unit tested; `PatchouliBooks1122` supplies the ids from the registries):
  items `mod:item:meta` become the flattened item (`mod:item_3`), also in icons, `spotlight` pages and template components; multiblock
  `mapping` blocks go through the state bridge (`mod:block[meta=3]`); `crafting` recipe names become the id of the data-pack recipe the
  layer generated (`mod:name_code`); `smelting` pages (1.12 names the input item) become recipe pages of the generated furnace
  recipe, or a `spotlight` of the input when there is none; page types get `patchouli:`; template pages and includes get the book's
  namespace; template component types get `patchouli:` (the modern reader drops unknown types, which left every template page blank);
  `advancement` locks are kept for vanilla advancements and for the mod advancements the layer converted (see [1.12.2 advancements](#1122-advancements));
  a lock on any other advancement would hide the entry for good and is dropped; values 1.12 processors return are read as modern ids (stacks are
  serialized with the modern item id, renamed vanilla entities such as `zombie_pigman` get their modern name); resource ids are lower-cased;
  `creative_tab` maps the 1.12 tab names to modern tabs (an unknown tab is dropped).
* **The book item.** `getBookStack("mod:book")` returns the modern guide book stack with its `patchouli:book` component, wrapped for legacy
  code (the `patchouli:guide_book` item is visible in the legacy item registry, so 1.12 recipes and loot that name it work, and a stack with
  the 1.12 NBT tag `patchouli:book` becomes the modern book stack and back).
* **Other legacy versions.** The loader bridge (`LibraryBridges`: `Bridge("patchouli", "vazkii/patchouli/api/", "patchouli", "patchouli")`,
  `bridges.patchouli.enabled`, skipping the legacy Patchouli jar) does not depend on the Minecraft version: it applies to every legacy version
  that is or will be added. Patchouli exists for 1.12.2 and for 1.14 to 1.20; the 1.20.1, 1.19.2, 1.18.2 and 1.16.5 layers are in-place remaps
  onto NeoForge 1.21.1, so their `PatchouliAPI.get()` calls resolve against the real modern API directly and only the books need converting.
  Each version adds one `BookConverter` (interface and registry `BookConverter.BY_VERSION`, with a unit test): 1.12.2 is the table above; for
  1.14 to 1.20 the files are already in `data/` with the modern structure, and the converter has to turn `mod:item{nbt}` stacks into
  `mod:item[components]`, move the contents to the resource pack (`use_resource_pack`), and map renamed fields (`extend`, multiblock `pattern`
  keys, `advancement`/`flag`). No converter is registered for them yet because those layers do not exist.

## 1.12.2 fluids

`FluidBridge1122` registers every Forge 1.12.2 `Fluid` the way a 1.21.1 mod adds a fluid. Each one gets a `FluidType` (density, viscosity
as swim speed, temperature, luminosity, gaseous fluids are not swimmable, fill/empty sounds, the legacy name; on the client
`client/Fluids1122` gives it the legacy still/flowing/overlay textures, added to the block atlas, and its colour). A fluid whose block is a
fluid block (`BlockFluidClassic`, `BlockFluidFinite`, any `BlockFluidBase`, or a mod's `BlockLiquid`) gets a source and a flowing
`BaseFlowingFluid` (`<mod>:<fluid>`, `<mod>:flowing_<fluid>`), and its block (`Legacy1122FluidBlock`) holds their states: level 0 is the
source, other levels are flowing states with the level scaled to 1-8 (`quantaPerBlock`; finite fluids by their quanta). So the fluid renderer
draws it in the block's legacy render layer (the block model is not drawn), entities swim and are pushed through vanilla code, and worldgen
lakes placed with the fluid block are fluids too. The legacy block still flows by its own `updateTick` (the modern fluid never ticks or
spreads), so `canDisplace`, `displaceIfPossible`, `onEntityCollision` effects, mixing in `neighborChanged` and `drain`/`place` keep running.
A fluid with a block or a universal bucket (`FluidRegistry.addBucketForFluid`) gets a bucket: the mod's own `ItemBucket(fluidBlock)` when
it has one, else a generated `BucketItem` `<mod>:<fluid>_bucket` (NeoForge's fluid container model: the vanilla bucket with the fluid's
texture and colour; in the Tools tab). The empty vanilla bucket picks a source up through the legacy `drain` (`BucketPickup`); a filled bucket
places the legacy block at level 0. Legacy code sees the generated bucket as Forge's universal bucket with the fluid in its tag (Forge's
format), so `FluidUtil.getFilledBucket`, `UniversalBucket.getFilledBucket(ForgeModContainer.getInstance().universalBucket, fluid)` and
`FluidBucketWrapper` work even in preInit, before the modern bucket exists, and recipes using that stack get the modern bucket. The buckets
have NeoForge's fluid item capability (tanks and pipes fill and empty them). Not mapped: a fluid block that is neither `BlockFluidBase` nor
`BlockLiquid` (a bare `IFluidBlock`) and a `BlockLiquid` of no registered Forge fluid stay plain legacy blocks; gases render like liquids
(the modern fluid renderer has no upward fluids).

## 1.12.2 advancements

1.12 mods ship advancements as `assets/<mod>/advancements/**.json` (read from the mod's jar); the modern game reads `data/<mod>/advancement/**.json` in
another format. `Advancements1122` converts every file when the data pack is built (item subtypes, entity types, recipes and biomes need the
registries) and serves the result from the bottom data pack, so world data packs replace or remove them like any mod's advancement; the
conversion rules are `AdvancementConverter1122` (pure JSON, unit tested). The server logs `1.12.2 advancements of mod jars: N converted ...` and,
once started, `1.12.2 advancements loaded by the server: X of N`.

- **Display:** icon `{item, data}` becomes `{id}` of the flattened item (an unknown item shows a barrier), title/description text components,
  `frame`, `background`, `hidden`, `show_toast`, `announce_to_chat` and `parent` carry over (mod advancements whose parent does not exist become roots).
- **Rewards:** `experience`, `recipes` (ids of the generated data pack recipes, `mod:name_code`) and `loot`; `function` is dropped (logged).
- **Vanilla triggers** become the modern conditions (`items` with `data` become the list of the item's flattened subtypes): `inventory_changed`,
  `consume_item`, `enchanted_item`, `item_durability_changed`, `used_totem`, `filled_bucket`, `placed_block`, `enter_block`, `recipe_unlocked`, `tick`,
  `location` (biome, dimension, position, vanilla structures), `changed_dimension`, `effects_changed`, `player_killed_entity`, `entity_killed_player`,
  `player_hurt_entity`, `entity_hurt_player`, `tame_animal`, `bred_animals`, `summoned_entity`, `villager_trade`, `cured_zombie_villager`,
  `construct_beacon`, `brewed_potion`, `levitation`, `nether_travel`, `impossible`. Entity predicates become `entity_properties` conditions.
  What cannot be expressed (an entity, item or block the layer did not register, a structure of a mod's own world generator, a trigger 1.21 does
  not have) makes that criterion `minecraft:impossible` and is listed in the log once per kind; NBT and damage-type conditions are dropped.
- **Triggers of mods** (`CriteriaTriggers.register(new MyTrigger())`): the criterion becomes `legacyconnector:legacy` carrying the original conditions;
  when a player's advancements start listening, the mod's own `ICriterionTrigger.deserializeInstance` parses them and its `addListener` gets a
  legacy listener whose `grantCriterion` awards the criterion. Mods keep firing their triggers from code as in 1.12.
- **Code:** `AdvancementManager.getAdvancement`, `EntityPlayerMP.getAdvancements().grantCriterion/revokeCriterion/getProgress` are views over the
  modern server's.
- **Not done:** 1.12 `.mcfunction` rewards, `killing_blow` and damage-type conditions, item/entity NBT conditions.

## 1.7.10 achievements

1.7.10 mods' achievements (`new Achievement(...).registerStat()`) and `AchievementPage`s are written to the generated data pack as advancements
(`Achievements1710`): each page is a tab (a generated root named after the page; achievements of no page, or hung off vanilla ones, are in a
"Legacy achievements" tab), parents are kept, the icon is the achievement's item, title and description are the achievement's translation keys.
The criterion is `impossible` and is awarded from `EntityPlayer.addStat` when legacy code earns the achievement (and at login for those already
recorded), so the advancements screen shows what the legacy record says. The legacy toast stays; the advancements do not toast or announce.

## Possible book bridges

Other book systems that could be shown as modern Patchouli books by a generic converter (not implemented; the effort is for a generic
conversion of the content into `book.json` + entries, not a per-mod fix):

| Legacy book system | Modern equivalent | Effort |
|---|---|---|
| Guide-API (1.7.10 and 1.12 `amerifrance.guideapi`) | Patchouli (or the Guide-API port) | Medium: books are registered in code (`IGuideBook`, categories, entries, pages of text/recipes/images); a generic walk of the registered structure could write Patchouli categories and entries |
| Thaumonomicon (Thaumcraft 4/6 research) | none (progression system, not a book) | High: research has prerequisites, aspects and a puzzle UI; only a read-only entry list is realistic |
| Lexica Botania (Botania 1.7.10 lexicon) | Botania's own Patchouli book | Low for the book itself (modern Botania ships it), but the legacy lexicon is mod-internal; only entry text could be exported |
| Tinkers' Construct manual (1.7.10 and 1.12) | Tinkers' Construct's modern Patchouli-style manual | Medium: pages are an in-jar XML and a custom page renderer; text/image/recipe pages map, interactive ones do not |
| Forestry and Mystcraft books | none | Forestry's handbook is not a book system; Mystcraft's notebooks are items holding data, not documentation |
| NEI handbook / Waila-style help | JEI | Already covered by the NEI bridge |

## NEI → JEI recipe categories

Every `TemplateRecipeHandler` a mod registers through its `NEI*Config` plugin becomes one JEI category
(`<mod>:nei_<handler class>`, 166 pixels wide like NEI's recipe area; 65 high, or 130 for handlers that show one
recipe a page). Its title is the handler's `getRecipeName()` (translated when it is a key); its icon and catalysts are the
machines that run it: the stacks registered with NEI's `API.addRecipeCatalyst`, else the mod's block or item whose name best
matches the title and the handler's class name, else the vanilla machine of the `crafting`/`smelting`/`brewing` ids. `<mod>` (the
mod JEI names) is the machine's mod, else the mod whose jar holds the handler, else the mod most of its results come from. Its recipes are the ones the handler lists for its overlay id and the ids of its transfer rectangles; JEI's
"recipes / uses of this item" ask the handler with `loadCraftingRecipes("item", stack)` / `loadUsageRecipes("item", stack)`, as
NEI did. Each recipe keeps the handler instance that loaded it and its index there, and JEI's `draw` runs the handler's own
`drawBackground(i)` and `drawForeground(i)` (which calls `drawExtras(i)`) inside the legacy GUI render context, at NEI's origin
(where the handler's `PositionedStack`s are). So whatever the handler draws appears: the machine picture, fuel/energy/fluid
gauges, progress bars, temperatures, text. `TemplateRecipeHandler` implements NEI's defaults (`drawBackground`: region
(5, 11, 166x65) of `getGuiTexture()`; `drawForeground`: rebinds it, then `drawExtras`; `drawProgressBar` in its eight
directions); `cycleticks` follows the clock, so progress bars animate. A handler whose drawing throws is logged once.

Texture names: `getGuiTexture()` is a legacy location string. Domain-qualified names (`witchery:textures/gui/distiller.png`)
map like any legacy texture. Reika's handlers return class path files (`/Reika/RotaryCraft/Textures/GUI/blastfurngui.png`) and
bind them through DragonAPI's `ReikaTextureHelper` (raw GL ids, see [Rendering](Rendering.md)); if such a name reaches the texture
manager anyway (`new ResourceLocation("/Reika/...")`) it is read from the mods' class path with its original case and
registered once as `legacyconnector:classpath/<path>` (a missing file gets the missing texture once, never a lookup per frame).

Fluid slots: NEI had none (handlers drew tanks themselves). A cached recipe of the layer's own handlers can implement
`NeiBridge.FluidSlots` to add fluid inputs and outputs (legacy `FluidStack` or 1.4.7-1.5.2 `LiquidStack`, via
`NeiBridge.fluidSlot`); JEI indexes them, so "uses" of a fluid find the recipe.

Mods without an NEI plugin whose machine recipes are plain lists get small handlers under `compat/mods` (keyed by the mod's
classes, read by reflection, inert without the mod): BuildCraft 1.4.7-1.6.4 Assembly Table and Refinery, Railcraft 1.4.7 Rock
Crusher and Rolling Machine, Forestry 1.4.7-1.5.2 Carpenter, Squeezer, Centrifuge, Fermenter, Still, Bottler, Moistener and
Thermionic Fabricator.

Crafting stations: a legacy block whose tile entity looks recipes up in the crafting manager (`CraftingManager.findMatchingRecipe`,
or `getRecipeList()` plus `IRecipe.matches`, in the tile class, its superclasses or nested classes) is a catalyst of JEI's crafting
category, so its "uses" list every crafting recipe (BuildCraft's Autocrafting Table and Advanced Crafting Table). Found from the
bytecode, then confirmed per subtype by creating that subtype's tile entity (`v1_7_10/bridge/CraftingStations`).
`-PneiDump` on `runServerSubTest` logs each handler's recipe count, fluid recipes, catalysts and the crafting stations ("NEI DUMP").

## Creative listing of 1.4.7 to 1.6.4 mods

A 1.4.7 to 1.6.4 block or item has a creative tab only when the mod called `setCreativeTab`. RedPower 2's world blocks (ores, rubber
wood, leaves, sapling) set none and list their stacks through the Forge hook `Block.addCreativeItems(ArrayList)` (or `getSubBlocks`),
which NEI and the search list read; no tab did. The modern creative screen and JEI only show what a tab lists, so those items existed but
could not be found. Rule (`CreativeTabBridge.registerUnlistedTabs`): for mods of source version 1.4.7, 1.5.2 or 1.6.4, an item with
no tab whose block or item class (the mod's own, below the shim base) declares `addCreativeItems`, `getSubBlocks` or `getSubItems` joins
a tab `legacyconnector:unlisted_<mod>` named after its mod, with exactly the stacks that listing returns. Items without such a listing
(multiblock parents, technical blocks) stay hidden, as in the original. The mod's own `addCreativeItems` is called directly when
it declares one (shim `BlockFlower` is 1.7.10's coloured flower and would list nine vanilla subtypes for RedPower's plants block).

## Block subtypes (flattening)

A 1.7.10 block has 16 metadata values, and its item usually lists some of them as subtypes (wool colours, Chisel variants,
machine types). Legacy Connector registers one modern block per legacy block with the metadata as a `meta` property, and one
modern item per subtype (`mod:name`, `mod:name_1`, ...). Modern code takes a block item's block and places or compares its
default state (EvilCraft's display stand per planks item, Rechiseled, Cyclops Core's `BlockHelpers`, framed and copycat
blocks), so with one block every subtype came out as metadata 0 (EvilCraft even made duplicate creative tab stacks, see
`CreativeTabDuplicateMixin`). As in the 1.13 flattening, each subtype now has a block of its own
(`v1_7_10/bridge/BlockFlattening1710`, config `blocks.flattenSubtypes`, default on):

- For every metadata value `N > 0` that a subtype item places (`ItemBlock.getMetadata(damage)`), a *member* block
  `mod:name_N` is registered once all legacy mods have loaded. It is the same legacy block (a `LegacyBlockAdapter` with the
  base block's properties and behaviour) whose default state is metadata `N`. The subtype item's `BlockItem.getBlock()`,
  `Item.byBlock` and the member's `asItem()` point at each other, the member is named after its subtype, and it gets the
  mineable/tool tier tags of its own metadata.
- A member also holds the metadata values the block drops as that subtype (`damageDropped`): a birch log rotated to
  metadata 5, 9 or 13 stays in `name_1`. Its `meta` property only has those values (a single value: no property). Metadata
  without an item of its own stays in the base block `mod:name`, which keeps its id and all 16 values. Each legacy block
  gains at most 16 block states however many subtypes it has.
- Legacy code sees no difference: `World.getBlock`/`getBlockMetadata` read any member, `setBlock`/`setBlockMetadata`
  write the member that owns the metadata. A metadata change that moves the state to another member of the same legacy
  block is not a new block: no `breakBlock`/`onBlockAdded`, the tile entity stays (the host block entity type accepts
  every member), scheduled ticks and block events queued for the legacy block still run (`ServerLevelBlockFamilyMixin`) and the
  client keeps its block entity (`LevelChunkBlockFamilyMixin`). `LegacyBlockAdapter.metaOf(state)` reads the metadata of
  any member; `LegacyBlockAdapter.META` is only the base block's property.
- Models: a member's blockstate file points at the base block's per-metadata models (`block/name_mN`).
- Saved worlds hold `mod:name[meta=N]` base states. When a chunk loads, states whose metadata a member owns now are moved
  into it, in place (same legacy block and metadata, tile entity kept). With `blocks.flattenSubtypes = false` the members are
  still registered, nothing points at them, and the same conversion moves their states back into the base block: switching
  either way loses no block.

### 1.12.2: ore blocks split by their block tags

A 1.12.2 block is one modern block with a `meta` property (`Legacy1122Block.META`). A block tag names a whole block, so a block that holds
ores of several metals, grounds or mining levels cannot have exact block tags: Thermal Foundation's `ore` (copper, tin, silver, lead, aluminum,
nickel, platinum, iridium, mithril) could only be in `c:ores`, not in `c:ores/copper`. After postInit (`SubtypeBlocks1122.register`, before the
deepslate variants) every plain legacy block (no tile entity, no fluid) that has an ItemBlock and ore dictionary `ore*` entries is checked, from its
own data only: for each stack metadata the key is its `c:ores/<metal>` tags, its ground (`OreHost`: stone, sand, gravel, netherrack, end stone),
and the harvest tool and level of its state. When the keys differ the block is split into one modern block per group of equal keys:

- The group of the first subtype stays the original block `mod:name`; every other group is `mod:name_<lowest stack metadata of the group>`
  (a `SubtypeBlock1122`: the same legacy block behind it, the same `meta` property with the same values, the same `getStateFromMeta`/`getMetaFromState`,
  drops, pick block, hardness, sounds). Items are unchanged (`mod:name`, `mod:name_1`, ...); an item places the block that holds its metadata
  (`Legacy1122BlockItem.getPlacementState`), `Item.byBlock` of each block is its first subtype item. Blockstate files of the other blocks are copies of the
  original's (`TwinOreAssets1122`).
- `StatesBridge1122.toModern` sends a legacy state to the block that holds its metadata (`SubtypeBlocks1122.canonical`), so world generation by
  metadata, `World.setBlockState` and `getBlockState` of a legacy mod see no difference; `toLegacy` already reads `META` from any `Legacy1122Block`.
- Block tags (`ToolTags1122`) are computed per block from its own subtypes: `c:ores`, `c:ores/<metal>`, `c:ores_in_ground/<ground>`, `mineable/<tool>` and the
  `needs_*_tool` tier. Thermal Foundation's nine metals and five fluid ores (oil sand, oil shale, destabilized redstone, energized netherrack, resonant
  end stone) each get their own tags. Item tags were already exact per subtype.
- Deepslate variants (`TwinOres1122`): the variant of the original block keeps its id and items; each other block with stone ores gets
  `mod:name_N_deepslate` (blocks only; the items stay the variant's). A variant of the original block none of whose stone ores is in the original
  (`compat`: Thermal's `ore_fluid_deepslate`, since oil sand is not a stone ore) only exists for old saves and carries no tags.
- Saved worlds: the original block (and the original's deepslate variant) keeps all sixteen values, so a chunk saved before the split loads as before.
  `SubtypeBlocks1122.normalize` (on `ChunkEvent.Load`) moves its states whose metadata another block holds now into that block, in place (palette check first,
  no block updates; these blocks have no tile entity). Nothing is lost whichever order mods and saves were made in; a split that is not done (an id is taken,
  two groups place the same block metadata) leaves the block as it was.
- Not split: blocks with tile entities or fluids, and blocks without ore dictionary `ore*` entries (their per-subtype tags are not told apart). Blocks that
  differ only in a tool tag but are no ores keep one block.
- Not flattened: blocks whose items all place metadata 0 (the subtype lives in the tile entity), deepslate ore twins (one
  twin per legacy block, all metadata), and a member id another block already has (that subtype stays in the base block).

1.12.2 is not flattened yet: there an `ItemBlock` is one modern item (no per-subtype items), so the flattening would first
need per-subtype block items.

## Translations

1.7.10 had two tables: the server's `StringTranslate` (what `StatCollector` reads) and the client's `Locale` (`I18n`, which
replaced the server table once resources loaded). FML read every mod jar's `assets/<domain>/lang/en_US.lang` into the server
table before constructing the mods, so mods translate in static initializers: ReactorCraft builds its ore names
(`ore.cadmium` -> "Cadmium Ore") in the constructor of its ore enum, and ElectriCraft and RotaryCraft do the same. How the
layer serves each source:

- Lang files of a jar become `assets/<ns>/lang/<code>.json` (loader, `LegacyResourceConverter`), which the client loads like
  any mod's. Before the first 1.7.10 mod is constructed, `Platform1710` also reads every legacy jar's `en_US.lang` into
  `GeneratedTranslations`' bundled table (`LanguageRegistry.mcc$loadLanguagesFor`), as FML did: `StatCollector` answers from it
  on the server and on a client whose languages are not loaded yet. These entries are not exported again.
- Code-registered strings (`LanguageRegistry.addStringLocalization`/`addName`, writes to `StringTranslate.languageList`) go to
  `GeneratedTranslations`, exported as `assets/legacyconnector/lang/<code>.json` of the generated pack on every reload.
- Vanilla 1.7.10 keys (`tile.stone.name`, `item.ingotIron.name`, subtypes such as `tile.cloth.red.name` or
  `item.dyePowder.blue.name`, entity and attribute names) map to their modern keys (`VanillaNames.modernKey`, through the legacy
  wrapper of the vanilla block or item, so the key names the modern object the bridge maps it to). The legacy `getLocalizedName`
  of a vanilla wrapper returns the modern block's name: ChromatiCraft's hidden ores name themselves `Blocks.stone.getLocalizedName()`.
- On the client, a key the loaded languages miss is looked up in all of the above (`ClientLanguageLegacyKeysMixin` ->
  `LegacyLang`), so strings registered after the last resource reload and legacy vanilla keys also resolve in a
  `Component.translatable` (item and block names, Jade/WTHIT). Only misses pay.
- Names: a legacy item that overrides `getItemStackDisplayName` is named by it; otherwise its name is the translatable
  `<unlocalized>.name`. A modern block's `getName()` (Jade without a pick item) is the legacy `getLocalizedName` when the block
  overrides it, else its lang key.

## Sounds

- World sounds (`World.playSoundEffect`, `playSoundAtEntity`, ...) become modern level sounds; client sounds (`SoundHandler.playSound` with
  `PositionedSoundRecord`s or a mod's own `ISound`/`ITickableSound`) become sound instances that keep the legacy object's volume, pitch,
  position, repeat and attenuation, and stop when the mod stops them. Sounds naming a file instead of an event (DragonAPI's
  `custom_path:Reika/.../x.ogg`) are played from that file (`LegacySoundFiles`).
- **Volume sliders:** 1.7.10 took a sound's category from its sounds.json event (`"category": "block"`); the loader keeps it as
  `legacy_category` (the modern format has none) and the sound plays under the matching `SoundSource` (block, hostile, neutral,
  player, ambient, weather, record, music, master). Events without one play under the entity's own slider (`Entity.playSound`,
  `playSoundAtEntity`), as blocks (other world sounds) or master (client sounds).
- **Names:** `modid:name` is the mod's event. A name without a domain was minecraft's in 1.7.10: one a mod declares in its own
  `assets/minecraft/sounds.json` plays that event, one in the mod's own sounds.json plays the mod's, and the 1.7.10 vanilla names
  (`mob.zombie.say`, `game.hostile.die`, `random.pop`...) are translated to their 1.9+ events (`SoundBridge`). Only names 1.7.10 itself
  declared are translated, each to its exact event: an unknown `mob.<mob>.<x>` is not guessed to a modern mob's ambient or hurt sound.
- **Mob sounds:** a legacy mob's idle, hurt and death sounds are its `getLivingSound`/`getHurtSound`/`getDeathSound`, and a mob that
  overrides `playLivingSound` plays its idle sounds through it. (OreSpawn's beaver sounding like its frog is the mod's own choice: both
  use `orespawn:scorpion_hit` as their hurt sound.)
- **Fall-off with distance** (`LegacyAttenuation`): 1.7.10's sound library computed a linear source's gain itself, `1 - distance / range`
  with range 16 blocks times the volume when that is above 1 (a volume above 1 only reaches further, the gain is capped at 1). The modern
  engine leaves the fall-off to OpenAL, which does not attenuate stereo files, and most mods of that time ship stereo files (111 of
  ChromatiCraft's 147): their hums and pulses played at full volume however far away. Legacy positioned sounds (client sounds, and world
  sounds of a legacy mod's namespace) therefore play without OpenAL attenuation and with the 1.7.10 gain recomputed every tick from the
  camera distance; loops out of range start silent and fade in.

## Vanilla texture and model renames (1.12.2)

Mod models and blockstates name vanilla textures the 1.12 way (`blocks/planks_oak`, `items/dye_powder_blue`). The loader's
`resource/VanillaTextureRenames` maps them to 1.21.1 (`block/oak_planks`, `item/lapis_lazuli`) from
`loader/src/main/resources/legacyconnector/resource/vanilla-texture-renames.tsv` (about 420 rows, block and item names kept apart); the runtime
`VanillaTextures1122` reads a copy that `build.gradle` puts into the mod jar. The table comes from the MIT-licensed Retromod project (see
`THIRD_PARTY_NOTICES.md`) and every row is checked against the 1.21.1 client jar: the new texture exists and the old one is gone. Vanilla model
parents that were renamed live in `LegacyResourceConverter.MODEL_RENAMES`. Ore dictionary names map to common tags in `OreDictBridge` (`SPECIAL`
for exact names, prefixes such as `ingot` for the rest).

## Energy per version

Every legacy energy system is exposed as NeoForge's `Capabilities.EnergyStorage` (blocks and items) by default, in both directions: a legacy producer can feed a modern
consumer (the capability's `extractEnergy` calls the tile) and a modern producer can feed a legacy machine (its `receiveEnergy`). Modern block entities that offer
the capability are also visible to legacy code (1.7.10: `ModernCapabilityTile` is an `IEnergyHandler`; 1.12.2: a tile entity answering `CapabilityEnergy.ENERGY` and implementing
`IEnergyReceiver`/`IEnergyProvider`), so legacy generators and cables push into them. Rates are in [Configuration](Configuration.md).

| API | Versions | Adapter | Rate |
|---|---|---|---|
| CoFH RF `IEnergyReceiver` / `IEnergyProvider` / `IEnergyHandler` tiles, `IEnergyContainerItem` items, `EnergyStorage`, `TileEnergyHandler`, `ItemEnergyContainer` | 1.7.10 | `EnergyBridge` | 1 RF = 1 FE |
| CoFH RF monolithic `IEnergyHandler` (`canInterface`) | 1.6.4, 1.5.2, 1.4.7 (late builds) | forwarded to the 1.7.10 shim; a bridge method adds `canConnectEnergy` | 1 RF = 1 FE |
| Redstone Flux `cofh.redstoneflux.api` (`IEnergyReceiver`, `IEnergyProvider`, `IEnergyHandler`, `IEnergyConnection`, `IEnergyStorage`, `IEnergyContainerItem`) and `.impl` / `.util` helpers | 1.12.2 | `EnergyBridge1122` (tiles and items) | 1 RF = 1 FE |
| Forge Energy `CapabilityEnergy.ENERGY` on tiles and items | 1.12.2 | `BuiltinAdapters.energy1122`, `ItemCapabilities1122` (entities are not bridged) | 1:1 |
| IC2 EU `IEnergySink` / `IEnergySource` tiles, `IElectricItem` items | 1.7.10 only | `ForeignEnergy1710` (reflection) | `energy.fePerEu` = 4 |
| BuildCraft MJ `IPowerReceptor` (`PowerHandler` 4.x, `IPowerProvider` 3.x) | 1.7.10 only | `ForeignEnergy1710` (receive only) | `energy.fePerMj` = 10 |

## JEI 1.12 → JEI recipe categories

1.12.2 mods integrated with JEI 4 directly (`mezz.jei.api`). Those packages share their names with the modern JEI's but not their
shapes, so references to `mezz.jei` in legacy jars are relocated into the 1.12.2 shim (bridge `jei1122`,
`bridges.jei1122.enabled=false` switches it off); a JEI 1.12.2 jar itself is not loaded. The runtime (`compat/jei/Jei1122Bridge`, a
modern `@JeiPlugin`) finds the legacy plugins by their `@JEIPlugin` annotation and calls them in JEI 4's order: `registerItemSubtypes`,
`registerIngredients`, `registerCategories`, then `register(IModRegistry)` (already while the modern JEI registers its categories,
because it asks for catalysts before recipes), and `onRuntimeAvailable`.

- Each legacy `IRecipeCategory` becomes a modern category `<getModName()>:<uid>` of its background's size. Drawing runs as legacy
  GUI drawing: the background at the recipe origin, the category's `drawExtras`, the wrapper's `drawInfo`, as JEI 4 did. Tooltips
  come from the category's and the wrapper's `getTooltipStrings`.
- Recipes come from `addRecipes`; objects that are not wrappers go through the factory registered with `handleRecipes`.
- `setRecipe` lays out its slots on a stand-in `IRecipeLayout`: item slots (an 18-pixel frame, the item one pixel in), fluid slots
  (size, capacity, overlay), `set(IIngredients)` (inputs into the input slots and outputs into the output slots, in slot order),
  slot backgrounds, tooltip callbacks and `setShapeless`. They become modern slots. `ICustomCraftingRecipeWrapper` lays out its own slots.
- `IGuiHelper` is JEI 4's: texture drawables with padding and masks, animated drawables, tick timers, the crafting grid helper,
  item icons. `IStackHelper`, `IIngredientRegistry` (all items, fuels) and `IIngredientBlacklist` (hidden at runtime) are backed by
  the game's registries.
- `addRecipeCatalyst` becomes a modern catalyst (also for the vanilla categories), `addRecipeClickArea` a clickable area of the
  mod's GUI, `IAdvancedGuiHandler.getGuiExtraAreas` an extra area JEI's overlay avoids, and `addIngredientInfo` an information page.
- JEI 3 style plugins work too: `addRecipeCategories`, `addRecipeHandlers` (`IRecipeHandler`: recipe class, category, wrapper) and `addRecipes(Collection)`
  (resolved through the handlers once the plugins have registered), `IRecipeRegistry.addRecipe/removeRecipe/getRecipeWrapper`, `IItemListOverlay`,
  `IItemBlacklist`, `BlankModPlugin`. Slots with their own inset (`IGuiIngredientGroup.init(..., renderer, x, y, w, h, insetX, insetY)`) and
  `IGuiHelper.createDrawable(texture, u, v, w, h, textureWidth, textureHeight)` are supported.
- Recipes a plugin adds to the vanilla categories become modern ones: anvil and brewing (`IVanillaRecipeFactory`), crafting (shaped when the wrapper is
  an `IShapedCraftingRecipeWrapper`, else shapeless; `ShapedRecipesWrapper`, `ShapedOreRecipeWrapper` and `ShapelessRecipeWrapper` are provided for plugins that
  build on them) and smelting (one input, one output). The modern recipe lists the items of the slots (the 1.12 subtypes are items of their own).
- A mod's own ingredient type (`IModIngredientRegistration.register`, under both package names JEI 4 used) becomes a modern JEI ingredient type whose helper and
  renderer call the legacy ones (unique id, name, mod, tooltip, drawing); its slots in `IGuiIngredientGroup` are modern slots of that type at the size the plugin gave.
- Ghost ingredient handlers are modern ghost handlers of the legacy container screens; `IRecipeRegistryPlugin` is a modern recipe manager plugin for the bridged categories.
- Recipe transfer (the plus button): a slot-range registration, a legacy `IRecipeTransferInfo` and JEI's `BasicRecipeTransferHandler`
  run on the modern JEI's basic transfer over the legacy menu's slots; a plugin's own `IRecipeTransferHandler` runs against the
  legacy layout rebuilt from the shown recipe (`IRecipeTransferHandlerHelper` errors become the modern ones; the universal handler is recorded only).
- Not bridged: other vanilla categories (fuel, brewing from a wrapper that is not the factory's), tag-style subtype handling (the layer gives every
  legacy item its own subtype interpreter), universal transfer handlers (recorded), and JEI internals beyond a few tiny ones (`ListMultiMap`, `Translator`,
  `ErrorUtil`, `Log`, `RecipeClickableArea`, `StackHelper`, `BasicRecipeTransfer*`, the crafting wrappers).

Example: Techguns registers 11 categories (ammo press, metal press, chemistry lab, fabricator, camo bench, charging station,
reaction chamber, ore drill, blast furnace, grinder, upgrade bench), each with its machine as catalyst and its GUI's click areas.
