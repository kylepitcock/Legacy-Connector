---
name: open-work-backlog
description: "Everything still open after release 0.3.18 (2026-11-03): shim gap worklists, resource gaps, skipped/unverified items, process notes; read this first when picking work back up"
metadata:
  type: project
---

State: release 0.3.18 published 2026-11-03. The user's standing goal is to FINISH all shim gaps and stubs ([[shim-completeness-goal]]); roadmap order in [[project-roadmap]]. Work through the lists below, re-run the probe after each batch (the site's Automated tab and Missing resources tab then show the effect), keep fixes generic ([[no-per-mod-code]]).

## 1. Shim worklists (the main job)
Per-version, member-level lists generated from the probe by `tools/compat/worklist.py` into this memory dir:
- [[shim-gaps-1710-missing]], [[shim-gaps-1710-stubs]], [[shim-gaps-1122-missing]], [[shim-gaps-1122-stubs]] (ranked by number of mods; summary and numbers in [[shim-gaps-from-probe]]).
- Work top-down. After a batch: `python3 tools/compat/probe.py <dir> --mc <ver> --json out.json`, `python3 tools/compat/worklist.py out.json --mc <ver> --out <this memory dir>` to refresh, and commit the new probe data (docs/data/*.json).
- Corpus dirs are scratch and gone between sessions: rebuild with `tools/compat/fetch_probe_mods.py <ver> <dir> --limit 700` (also fetches required dependencies) plus the local jars in `test-mods2/`, `test-mods/1.7.10/`, `test-mods/1.12.2/`, `test-mods/1.12.2-content/` (symlink them into one dir per version).
- Known big items: 1.7.10 NEI API extras (`codechicken.nei.api.API`, `LayoutManager`, `IRecipeHandler`, `NEIClientConfig`: GTNH-fork API, bridged to JEI per LibraryBridges), Thaumcraft API methods (`AspectList.add(AspectList)`, `ThaumcraftApiHelper`), `TileEntityBrewingStand` ctor, `EntityClientPlayerMP`; 1.12.2 Baubles `BaubleType`/`BaublesApi` members (Baubles->Curios bridge, 24 mods), `WorldServer` member, authlib/UUIDTypeAdapter (client). Stubs concentrate on Minecraft/MinecraftServer/Item/Entity/ServerConfigurationManager/WorldProvider/renderers (1.7.10) and ItemEnchantedBook/ItemMonsterPlacer/GameSettings/Minecraft/RenderGlobal/Block (1.12.2).

## 2. Missing resources (rendering smoke test)
The Missing resources tab (`docs/data/resources.json`, built by probe.py from `loader/.../tools/ResourceCheck`) lists vanilla files 1.12/1.7 mods name that 1.21.1 lacks; see [[resource-gaps-vanilla]] for the ranked list (vanilla model templates and texture renames to supply or add to `loader/src/main/resources/legacyconnector/resource/vanilla-texture-renames.tsv` / `LegacyResourceConverter.MODEL_RENAMES`, e.g. column_side, glass_pane_post_ends, cocoa_age*_s, redstone dust models, observer_back_lit, flower pot models, vine_*u). "Lost" = layer's job, "mod's own" = mod ships it missing too.

## 3. Known engine gap
[[1122-side-stripping-gap]]: 1.12.2 jars are not side-stripped (only the 1.7.10 `@SideOnly` is recognised); naive fix adds ~300 link errors.

## 4. Sinytra Connector review: skipped on purpose
(report: scratchpad `sinytra-report.md`, gone; the conclusions are here) Done: crash report header, mods.skip/mods.alias, per-direction energy rates, risky-mod loading warning, orphan lambda stripping (inactive for 1.12.2 until item 3), silent-failure self-test checks, probe regression diff, dependency auto-download, environment record. Not done: (a) ForkJoin common-pool context class loader (need unconfirmed: test Scala/akka and Java 8 mods first); (b) loader plugin SPI + separate "extras" jar: user chose option C instead (mod-specific code only under `compat/` packages, enforced by `tools/dev/check_mod_specific.py` + `tools/dev/mod-specific-baseline.txt`; revisit if outside contributors send per-mod fixes); (c) capability recursion guard (probably unneeded); (d) merging generated item definitions across resource packs (unverified). Unexamined risks from the report: registry-id stability of numeric ids when the mod set changes (esp. 1.12.2 subtype items `mod:name_1`), login-phase networking behind Velocity (our LegacyNetwork is play-phase only, untested behind a proxy), music engine silently killed by a global hook, dismissible warnings.

## 5. Implemented but not verified in a real client/game
- Risky-mod warning screen on the client (only server logs seen; `warnings.riskyMods=false` untested).
- Zero-rate energy directions (`energy.fePerEu.in/out` etc.): unit level only, no IC2/BuildCraft server run.
- Issue #113 fix (stack-aware crafting remainders): verified at item level with Refined Storage's cutting tool, not with Kindred Legacy or a real crafting grid. A draft reply for the issue exists but was NOT posted (ask the user first); ask the reporter to retest Void Scissors/Verdantizer.
- Silent-failure checks never ran against real 1.12.2 entity hosts (no suitable mods in the corpus: AoA3 etc. need library mods).
- First CI run of `.github/workflows/probe.yml` (weekly + on release) started at the 0.3.18 release: check `gh run list` for its result (needs push rights for the results commit; fails the job on regressions after committing).

## 6. Process notes
- Parallel subagents: use `isolation: worktree`, one branch each, merge with `git merge` (NOT `git pull --rebase` with merge commits: it rewrote hashes and conflicted). Give every test server its own `server-port` in its run dir and never `pkill -f serverSubTestRunProgramArgs` (kills everyone's run); `tools/dev/run-subset.sh` now kills only its own server.
- Don't compile while a probe's Gradle JVM is reading build/classes; avoid editing Java during a probe run (its next Gradle step recompiles).
- Probe runs take ~5-10 min per version for ~700-900 jars; rows in probe.json have 4 fields, or 7 when the resource check found something.
- Release steps: bump `mod_version` (PATCH), `./gradlew bundleJar`, `gh release create v<ver> build/dist/legacyconnector-<ver>.jar --notes-file ...` (see [[release-process]]); releases trigger the publish, description-sync and probe workflows.
