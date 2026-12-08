---
name: unfinished-2026-12-07
description: "START HERE when resuming: leftovers after the 2026-12-07 worker run (supersedes the 2026-12-03 list) and two testing traps on this Mac"
metadata:
  type: project
---

2026-12-07 run: all worker commits on master (89f75d128), reporters replied to. Little or nothing was client-verified.

Open: #329 BuildCraft stations (client only, cause unknown), #323 locomotive/bore not moving, #324 geothermal flicker (asked reporter), #143 Ars Magica compendium, #268 RedNet outline/conveyor, #125 Thaumcraft 6, #92 night_vision replacement ignored, #393 Topography strongholds, Witchery "Failed to fetch dispenser/mob spawner entity" (predates the run, needs own task).
Looked closable (reporter confirmed): #248 #357 #359 #327.

Testing traps on this Mac: `tools/dev/verify.sh` is written for the Windows machine (needs `python`, every tried suite skipped as missing jars), and `run-subtest` has no fixed world seed, so set `level-seed` before comparing two smoke runs.

2026-12-08 run (in progress when written): four issue workers on retests of nightly 305 (#324 #138 #248 #233 #322 #311 #382 #323 #329 #293 #312 #393) plus an older-issue backlog; results not merged yet.
