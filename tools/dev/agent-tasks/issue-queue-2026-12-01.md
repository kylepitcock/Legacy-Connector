# Issue queue (2026-12-01)

Dispatch list for `issue-worker` subagents (opusplan, `isolation: worktree`), one batch per worker, at most 4 at a time (16 GB machine; server
runs serialized by `/tmp/legacyconnector-server.lock`). Mark a batch `[running]` / `[done <branch>]` here as it goes. Lead merges branches into
master, gates, pushes, and comments on the issues (workers do not comment).

## Running / done
- [done master 1ddb3ab] A: #357 ExtrabiomesXL 1.4.7 (sapling rows, cattail, slabs/walls) + #382 Forestry sapling/deepslate textures
- [done master 1e75b96; drive/emitter textures open] B: #359 Applied Energistics rv9-i 1.4.7 (craftable entries empty, certus ore, textures, importer sides)
- [done master c967238; tank/landmark/quarry arm, Forestry deepslate ores open] C: #329 BuildCraft 1.4.7 (refinery JEI, crafting-table catalysts, tank/landmark) + #382 Forestry JEI machine recipes, pick block on leaves
- [done master 1f46cbc; charge pad, obscurator, geothermal flicker open] D: #324 IC2 Classic 1.12.2 (textures, meta 0, rubber wood) and 1.7.10 (explosions, fertilizer, re-equip animation)
- [done master c3dcbfc] #370 LOTR DynamicTexture off-thread upload (lead)
- [replied] #377 NTM Extended: out-of-memory kill suspected, asked for hs_err

1.4.7 jars from the FTB Direwolf20 1.4.7 pack (FTB API pack 70, version 185) are in the main checkout's gitignored `test-mods-147/`.

- [done master aa84f3d] #324 1.7.10 all-block-textures regression (default /terrain.png treated as a 1.4.7 sheet)
- [running 2026-12-01 late] IC2 1.7.10 leftovers (#324); item 5 (1.7.10 gameplay); item 6 (+#392, #391); item 7 (+#382 GUI text)

## Queue (priority order)
1. [running issue-worker] **1.12.2 mobs**: #379 Better Animals Plus (semi-transparent rendering, no natural spawns); #384 Animal Bikes bat bike (compose a legacy-layout
   bat sheet from the 1.20.5 bat texture, like `LegacyEntityTextures.pigman`); #113 Kindred Legacy armor attributes not applied (latest comment);
   #381 Cavern II bow mode cycling too fast, torch-mode orientation.
2. [running issue-worker] **Thermal 1.12.2**: #311 (furnace recipes lost after world reload incl. kelp; covers/servo previews inverted; covers in JEI/creative; Fluxbore/
   Fluxsaw, see latest comment); #293 (1.12.2 furnace manager, machine upgrade recipe path).
3. [running issue-worker] **1.7.10 content**: #380 HBM NTM bedrock ore never generates under depth-rock deposits; #337 AVP + MDXLib (many items and spawn eggs missing);
   #339 ApocalypseCraft (logs in the 2026-11-30 comment).
4. [running issue-worker] **Older versions / redstone**: #388 Sun's Son 1.5.2 (invisible fireball entities from the saber and the rest of the list); #284 Colored Redstone
   1.12.2 (repeater lock from the side, colour after delay change).
5. **1.7.10 gameplay**: #107 Witchery (Elle walks into lava instead of swimming and transforming); #183 Electroblob's Wizardry, #151 Fisk's
   Superheroes, #184 TF2 Stuff (weapons don't fire, white flamethrower): read the attached logs for concrete defects first.
6. **1.12.2 space**: #336 Galacticraft Legacy, #375 ExtraPlanets (sky overlay on planets, Kepler-22b biomes/ores, map transparency), #315 Fossils.
7. **1.4.7 rest** (jars already downloaded): #328 IC2 1.115, #327 Xycraft, #323 Railcraft: check which reported items are still open after the
   2026-11-30 fixes.
8. **Never answered**: #348 Thaumcraft 6 beta, #345 Candy World 1.12.2, #156 shader sky dot, #134 The Midnight, #133 AbyssalCraft, #10 OpenComputers.

Waiting on reporters (no work until they reply): #383, #376 (template titles, asked for jars/logs), #366 (need the jar), #367 (no generic target).
