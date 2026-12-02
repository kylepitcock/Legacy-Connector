# Issue queue (2026-12-02): workers wrapped up (usage), all commits merged at 7ac1c261d

Rules: exactly 4 workers; issues closed as completed are not worked on (#339, #348, #366, #380). Nearly nothing below was seen in a client.

Open leftovers:
- #323: minecart/chest cart/furnace cart recipes: UNCOMMITTED, never run, in .claude/worktrees/agent-af163d5a3aa1d6871 (Ids, RecipeBridge, v1_6_4/bridge/VanillaReplacements). Tunnel Bore movement, Rock Crusher/Rolling Machine in JEI.
- #382: Arboretum recipes (likely Forestry crafting.farms.enabled). #327: in-chunk lights.
- #329: JEI crafting stations missing client-side unexplained (logging added).
- #367: ask pending (config crossbow-shoot-nuke); NUCLEAR_BOMB RegistryObject vs DeferredHolder risk; PlayerRenderer.setupRotations injection dropped.
- #394: replaced End provider is ignored (DimensionManager.mcc$modDimensions skips -1/0/1).
- #293: Thermal upgrade recipes differ only by NBT Level; check JEI subtype handling; 1.12.2 furnace manager. #335: not started.
- #315: not investigated (mammoth trunk, Kitchen Cabinet textures, 4-tab limit). #113: name-tag glitch not confirmed.
- #337: mob AI (embryo/host entries), block rendering. #338: rocket/gun logic. #340: TFC-Florae FIELDS tree generator, JEI stop. #396: getRange fix not re-run.
- #393: confirm with Matter Overdrive in a client. #370: confirm dimension generates.
- Fork paojiao-connector: older commits 3db6a1382..cb16974dd (11-26..11-29) not reviewed (user was told).
