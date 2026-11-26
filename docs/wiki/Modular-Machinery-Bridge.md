# Legacy Modular Machinery addon bridge

This is a design and gap record, not an implemented compatibility claim. A 1.12.2 Modular Machinery addon cannot link directly to Modular Machinery Reborn (MMR) 3.0.27: the old classes are in `hellfirepvp.modularmachinery` and the native classes are in `es.degrassi.mmreborn`, and their recipe lifecycles differ.

## Evidence

The original Modular Magic 1.4.0 jar registers `ComponentWill`, `ComponentLifeEssence`, and, when the corresponding mods are loaded, `ComponentAspect`, `ComponentGrid`, `ComponentStarlight` and `ComponentConstellation` through the old `ComponentType.Registry.register`. Its constructor registers an event handler with a legacy Astral Sorcery starlight event in its signature; when only the native Astral API is available, resolving that signature fails before pre-initialization.

A class dependency scan of the original addon references 26 old Modular Machinery types, including `ComponentType`, `ComponentRequirement`, `MachineComponent`, `RecipeCraftingContext`, `MachineComponentTile`, `TileColorableMachineComponent`, container and GUI classes. The old `ComponentType.provideComponent(IOType, JsonObject)` creates the addon's own requirement. `ComponentRequirement` exposes check, start, finish and optional per-tick callbacks; `RecipeCraftingContext` supplies component selection, modifiers, restrictions and the machine controller. These are observable behavior, not merely names needed to satisfy class loading.

The native MMR `IRequirement` instead exposes `test`, `gatherRequirements`, a native `ComponentType`, a registered requirement type and codec. Native machine components are discovered by MMR's component manager. `IRequirementList` supplies `processOnStart`, `processOnEnd`, `processEachTick`, `worldCondition` and `inventoryCondition` hooks, which are candidate lifecycle entry points. Their ordering, simulation and failure behavior must be verified against the old engine. Matching names alone cannot preserve execution or make legacy component tiles discoverable.

## Required adapter boundaries

1. Provide the old component, requirement, tile and context API with compatible method descriptors. Keep legacy component instances and call their original `provideComponent` factory for the input JSON and IO direction. Retain failure information when a required integration cannot be resolved.
2. Register native component and requirement types through MMR's registry lifecycle, and give the native codec a stable way to preserve the old requirement type and complete JSON. Confirm the old addon's pre-initialization runs early enough for native registration; if not, use a discovery phase before registry freeze. A late registration silently dropped by the host is not a bridge.
3. Map native discovered block entities to their hosted legacy tile and its original `MachineComponent`. Translate IO direction, position, selectors and rotation. Preserve each legacy tile's normal capability and synchronization behavior.
4. Adapt native recipe checks and execution to the old `startRequirementCheck`, `canStartCrafting`, `endRequirementCheck`, `startCrafting`, `finishCrafting` and per-tick callbacks, including chance, modifiers, output restrictions, cancellation and failure handling. Verify timing against both engines before choosing a hook; repeated simulation must not consume inputs.
5. Supply a real controller and crafting context backed by the native controller, including the methods reached by the actual legacy callbacks. Adapt JEI display separately; do not substitute empty callbacks for missing behavior.
6. Bridge each optional legacy mod API actually reached by those callbacks to its modern provider. In particular, legacy Astral Sorcery starlight transmission and constellation objects require an evidenced equivalent; synthesizing the missing event alone does not implement starlight.

The DJ2 pack also has a separate native migration: its staged integration supplies aspect, life essence and demon-will hatches. That implementation does not execute Modular Magic's callbacks and is not evidence of generic addon support. Two machine structures still have unresolved legacy blocks and block-entity data, withholding 238 recipes; those structure conversions remain independent of this bridge.

## Verification needed

Use original jars from a local, unredistributed test fixture. First check linkage and registration of a small test addon, then run each callback with real components, including simulation versus execution, insufficient input, full output, multiple hatches, IO direction, rotation, cancellation, per-tick cost and recipe modifiers. Run the original addon with its dependencies and exercise each supported integration in a native MMR machine. Verify recipe display and persistence in a real client. No such runtime validation has been completed for this bridge.
