# Issue queue (2026-12-02, second run)

Four `issue-worker` subagents, one list each, in priority order. Work down the whole list; commit per fix. Issues closed as completed are not worked on.
Read every comment of an issue (not only the latest): earlier points that were never answered or marked "still open" count. Missing mod jars: download
them (pre-approved, any site; prefer Modrinth/CurseForge/mcarchive) into a gitignored `test-mods-*` directory and treat them as untrusted files.
Jars already present in the main checkout: `test-mods/`, `test-mods2/`, `test-mods4/`, `test-mods-147/`, `test-mods-issues/`.

## W1: 1.2.5 to 1.6.4 [running]
#327 (new comment: Xychoridite light redstone/light, tank forming retextures blocks), #382 (new comment: Farm Block recipes; config flags), #323
(uncommitted minecart recipe work in `.claude/worktrees/agent-af163d5a3aa1d6871`: finish and verify; Tunnel Bore, Rock Crusher / Rolling Machine in
JEI), #329, #328, #359, #357, #310, #312, #388, #325.

## W2: 1.12.2 tech and content [running]
#397 (new: PortalGun items invisible), #393 (new comment: SkyFactory 4 main menu without buttons, game does not start again; mclo.gs logs), #398 (new:
Skewers fish recipe conflict), #311 (new comment: Cache shows no item icon; older open points), #293 (1.12.2 furnace manager, upgrade recipes),
#113 (new comment: bow flickers to undrawn while drawing), #340 (Florae tree generator, JEI stop), #342, #392, #381, #391, #125, #89, #92.

## W3: 1.7.10 [running]
#394 (new comment: charm creative tab, replaced End provider / dragon fight / End generation), #370 + #245 (new comment: LOTR biome variants,
chunk NPE, horse "panic" NPE, grass and water colours, sky, z-fighting, commands missing), #324 (1.7.10 leftovers: charge pad, obscurator,
geothermal flicker, quiet sounds), #338, #147, #150, #143, #112, #144, #107, #105, #103, #151/#132, #268, #308/#332, #152, #106, #167.

## W4: 1.20.1, 1.12.2 space and visuals [running]
#396 (re-run world generation), #335 (Fazwrench: download the mod), #367, #383 and #376 (download the named mods), #309/#219, #303, #322, #320,
#250, #337 (AVP: blocks/tools/eggs textures, mob AI), #336, #375, #315, #345, #316/#252, #295, #247, #289, #282, #379, #384, #378, #158.

## Added to the running lists (all remaining open issues)
W1: #75 #78 #135 #136 #124 #177 #191 #318. W2: #284 #114 #133 #134 #168. W3: #128 #154 #183 #184 #178 #331 #344. W4: #10 #156 #302 #307.
Lead merges committed work every 5 minutes (`tools/dev/merge-workers.sh --push`).

## Scope: only issues that still need a fix
Dropped (fixed and awaiting the reporter, only untested, or waiting for information): #325 #78 #135 #136 #124 #177 #191 #318 (W1);
#133 #134 #168 #381 #391 #392 (W2); #167 #332 #331 #178 #183 #184 #151 (W3); #378 #379 #384 #282 #289 #320 #250 #219 #302 #307 #367 #158 (W4).
