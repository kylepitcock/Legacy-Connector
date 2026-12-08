# Legacy Connector: guide for agents and contributors

For AI agents of any vendor and for human contributors: how this project is developed and tested. Plain rules, no tool-specific syntax. **Before changing anything, also read `CLAUDE.md` in full**: despite its name it is the project's instruction file for every agent (roadmap order, build and test commands, per-version notes, release rules). `docs/wiki/Development.md` has the long form. The same guide is mirrored for other tools in `GEMINI.md`, `.github/copilot-instructions.md`, `.cursorrules`, `.windsurfrules` and `.clinerules`; edit `AGENTS.md` and keep those pointing here.

## What the project is

Legacy Connector runs unmodified old Forge/ModLoader mods on NeoForge 1.21.1 by translating their jars when the game starts. Three parts:
- **loader**: reads a legacy jar, renames and rewrites its bytecode, caches the result.
- **shim**: hand-written copies of the old Minecraft/Forge classes (`src/main/java/legacyconnector/v<version>`) whose methods call the modern game.
- **bridges**: turn legacy registrations into modern ones (blocks, items, recipes, world generation, capabilities).

## Taking over (new developer or new AI session)

### First hour

1. Install JDK 21 and the `gh` CLI (`gh auth login`). On macOS run `export JAVA_HOME=$(/usr/libexec/java_home -v 21)`.
2. Run `bash tools/dev/gate.sh`. Its last line must be `gate: ok`.
3. Read `CLAUDE.md`, then `tools/dev/agent-tasks/BRIEF.md` (where everything lives; read it instead of exploring).
4. Read `docs/agent-notes/README.md`: what earlier sessions learned and left open. Start with the newest `unfinished-*` note. These are dated snapshots; the code and the issues win.

### What a fresh clone does not contain

- **Test mods.** All `test-mods*/` folders are gitignored and mods must never be committed or redistributed. Get jars from the issue's links, Modrinth, CurseForge or mcarchive; `tools/compat/fetch_probe_mods.py` and `tools/dev/fetch_test_mods_1122.py` fetch sets.
- **`run-perfmods/`** (the performance mods for client tests; the list is in `CLAUDE.md`).
- **`.claude/agents/issue-worker.md`** (Claude Code only): copy it from `tools/dev/agent-tasks/issue-worker.md` as that file says, then restart.

### A "continue working" session

1. `git fetch`, then read every issue and comment newer than the last session. `python3 tools/dev/issue_digest.py <n>` summarises one issue and downloads its attachments.
2. Take regressions and fresh retests first, then older open items. Skip closed issues and ones that only wait for the reporter.
3. Reproduce or find the cause, fix, verify, commit one defect at a time.
4. Reply on the issues (rules below), if you have that role.
5. Before ending, record what is left in a new `docs/agent-notes/unfinished-<date>.md`.

### Running several agents at once

Optional; it costs more usage. The setup that has worked: one lead and four workers, each in its own worktree with a group of related issues (same Minecraft version or subsystem).
- Workers commit each fix as soon as it is done, and gate about once per 10 fixes, so little is lost if a run is cut off.
- Workers do not push or comment. The lead merges with `tools/dev/merge-workers.sh <branch>...` (gates the merged result before master moves; `--push` publishes it) whenever a worker reports, not only at the end.
- One game server at a time, or give each its own ports (`VERIFY_PORT_BASE`).
- Unmerged branches exist only on the machine that made them. Push or merge them before handing the machine over.

### Platforms

- `tools/dev/gate.sh` works on Windows and macOS.
- `tools/dev/verify.sh` is written for Windows (it needs `python`); on macOS its suites have been skipped as missing jars. Use `tools/dev/run-subset.sh` there.
- `run-subtest` has no fixed world seed: set `level-seed` before comparing two runs.
- Client tests: Docker (`tools/dev/docker-headless.sh`) on macOS, `tools/dev/quick-shots.sh` on Windows.

### Maintainer-only access

Releases and store publishing use repository secrets (`MODRINTH_TOKEN`, `CURSEFORGE_TOKEN`, `CLAUDE_CODE_OAUTH_TOKEN` for the Claude workflows). A new owner must set their own; never commit them. Every push to master publishes a nightly build that players use.

## Design rules (a change that breaks one is rejected)

1. **Fix generically.** Implement the missing legacy API so every mod that uses it works. Code keyed by a mod's name is allowed only under a `compat/` package, when no general fix exists and the mod is popular. A checker enforces this (`tools/dev/check_mod_specific.py`).
2. **Use native extension points.** Legacy content enters the game the way a 1.21.1 mod would add it: ores as placed features plus biome modifiers, village buildings as extra pieces of the vanilla village, chest loot as loot tables, recipes as data packs, containers as capabilities. No post-generation edits, no mixins that override results.
3. **Run the mod's own code.** Call the mod's original callbacks; do not re-implement a mod's behavior by hand.
4. **Never crash the host.** A legacy generator, renderer or handler that throws is logged once (throttled) and skipped.
5. **Real behavior, not empty stubs.** If a member can only be a no-op, say so and why in the commit and report.

## How a defect gets fixed

1. Read the report and its `latest.log` / `legacyconnector-report.txt`. Get the exact jar (downloading test jars is allowed; never commit or redistribute them; keep them in gitignored `test-mods-issues/<issue>/`).
2. Find the cause in the mod's bytecode (`javap`), not by guessing: which legacy member does it call, and what does the layer answer?
3. Fix the layer at that member. Look for the defect class, not the one symptom (example: one mod's `Math.abs` on a height exposed every "Y is never negative" assumption; one missing `xpCooldown` field broke every legacy XP-style orb).
4. Verify at the lowest tier that can show it (below), then one tier up if the defect is visible only there.
5. Commit on your own branch. Say what was run and what was not.

## Test tiers, cheapest first

| Tier | Command | Shows |
|---|---|---|
| Gate | `tools/dev/gate.sh` | compiles, shim index has no phantom field access, checks pass |
| Offline link check | `./gradlew checkLegacyMod -PlegacyJar=a.jar,b.jar` | every reference of the jars resolves; converted assets have their textures and models |
| Probe | `tools/compat/probe.py <dir> --mc <version>` | link result for a whole folder of jars; feeds the compatibility site |
| Regression suites | `tools/dev/verify.sh <suite ...>` | headless server self test of a named jar set, compared with `tools/dev/verify/baseline.json` |
| Scripted server check | `./gradlew runServerSubTest -PsubTestDir=<dir>` plus `tools/dev/js.sh` | a specific behavior with a fake player or a world scan |
| Real client | `tools/dev/quick-shots.sh`, `tools/dev/verify-client.sh` | rendering, GUIs, JEI, anything visible; performance mods (Sodium etc.) are on by default |

Things that bite:
- Use JDK 21.
- The translation cache (`run-*/.legacyconnector/cache`) hides loader and shim changes: delete it when in doubt. A loader change re-translates by itself (the cache key holds a content hash of the loader build); there is no version number to bump.
- When several servers run on one machine give each its own ports (`VERIFY_PORT_BASE=<n>`); a clash looks like every metric being 0.
- Never compile in a checkout while a game started from it is running.
- A passing link check or server suite proves loading, not behavior. Client defects need a client.

## Merging

- One branch per task, in its own git worktree. Merge commits, no rebases, no force pushes.
- master takes reviewed pull requests (see `CLAUDE.md`) and feeds an automatic nightly build. A change goes to master only after the gate and the suites of the versions it touches pass on the merged result.
- Client-visible changes that were never run in a client are held back or labeled as untested; they are not announced as fixed.
- Generated site data is pushed by workflows to the `site-data` branch, not to master.

## Issues and reports

- Every unfixed problem gets a GitHub issue. Reply to every reporter comment.
- Each reply states: the cause in plain words, what was changed, exactly what was tested (server, client, or not at all), and which build to retest. Comments written by an AI say so.
- Close an issue only when the reporter confirmed it or nothing in it is broken; silence is not confirmation.

## How another agent can help most

- Pick one open issue or one row of the ranked gap lists in `tools/dev/agent-tasks/` (start with `BRIEF.md`); do not start a later Minecraft version before the earlier one is stable (order in `CLAUDE.md`).
- Bring evidence: the bytecode that shows the cause, the suite table, log lines, screenshots (full-colour JPEG) for client work.
- Report in this shape: branch and commits; cause; fix; what was run with results; what is unverified; how to check it in game.
- Say "not tested" plainly. An honest partial result is more useful than a confident guess.
- Do not push, release, delete branches or comment on issues unless the maintainer gave you that role.

