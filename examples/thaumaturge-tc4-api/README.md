# Thaumcraft 4 addon API for Thaumaturge

This optional NeoForge mod backs the Thaumcraft 4.2.3.5 public API (`thaumcraft.api`) that translated Forge 1.7.10 addons call with the native Thaumaturge (the Thaumcraft 6 port for NeoForge 1.21.1), the way `examples/thaumaturge-tc6-api` does for 1.12.2 addons. It is a standalone build: the root Gradle build does not include it, no upstream class is committed, and the API classes come from your own Thaumcraft 4 jar.

```sh
./gradlew -p examples/thaumaturge-tc4-api build \
  -Ptc4Jar=/path/to/Thaumcraft-1.7.10-4.2.3.5.jar \
  -PlegacyRuntime=/path/to/native/.legacyconnector/cache/legacyconnector-runtime.jar \
  -PthaumaturgeJar=/path/to/native/mods/thaumaturge.jar
```

Put the built jar next to Thaumaturge and Legacy Connector, and leave the real Thaumcraft 4 jar out of the mods folder. The provider only installs itself when `ThaumcraftApi.internalMethods` is still the API's dummy handler, so it stays out of the way if a real Thaumcraft 4 is present. `bridges.thaumcraft1710.enabled=false` switches it off.

## What maps

| TC4 `IInternalMethodHandler` | Thaumaturge |
|---|---|
| `getObjectAspects`, `generateTags` | the item aspect index (`AspectIndexAccess`); native aspects become TC4 `Aspect` objects with the same tag, colour and components |
| `addWarpToPlayer`, `addStickyWarpToPlayer` | `WarpHelper.addWarp` (normal, temporary, permanent) |
| `isResearchComplete` | the native completion query when the Thaumaturge build has one; TC4 research keys (`ALCHEMICALMANUFACTURE`) resolve onto native ids by `Tc4ResearchKeys` (unit tested in the main build) |
| `getBonusObjectTags` | returns the base list |

Not mapped, logged once per call name and answering with a harmless default: wand vis (`consumeVisFromWand`, `consumeVisFromWandCrafting`, `consumeVisFromInventory`: Thaumaturge has no TC4 wands), `generateVisEffect`, `getStackInRowAndColumn`, `hasDiscoveredAspect` and `getDiscoveredAspects` (Thaumaturge's knowledge model differs).

Recipe and research registration (`addArcaneCraftingRecipe`, `addInfusionCraftingRecipe`, `ResearchItem.registerResearchItem`, ...) is plain Thaumcraft 4 API code that stores into the API's own lists; nothing in Thaumaturge consumes those lists yet, so addon recipes and research pages do not appear in the native mod.

This example was written against the Thaumaturge API names used by `examples/thaumaturge-tc6-api` and has not been compiled or run: no Thaumaturge jar was available when it was written.
