# Agent notes

Working notes kept by the AI agent across sessions, copied here on 2026-12-08. They are snapshots and may be out of date; `CLAUDE.md` and the code win. "User" means the maintainer.

- [Per-mod code policy](no-per-mod-code.md) — generic fixes first; mod-specific allowed (minimal, popular mods only) when no umbrella fix works
- [Project roadmap](project-roadmap.md) — order is in CLAUDE.md; Baubles→Curios style bridges; keep README/.gitignore updated
- [Dev testing](dev-testing.md) — testing traps CLAUDE.md does not cover
- [Release process](release-process.md) — nightly and stable channels, versioning
- [Shim completeness goal](shim-completeness-goal.md) — make as many legacy shims fully work as possible (no missing classes, no empty stubs); the probe measures it
- [Shim gaps from the probe](shim-gaps-from-probe.md) — ranked missing/stubbed shim classes for 1.7.10 and 1.12.2 (2026-11-03 snapshot) = the worklist
- [1.12.2 side-stripping gap](1122-side-stripping-gap.md) — SideOnlyStripper only knows the 1.7.10 annotation; naive fix adds 300 link errors, needs its own task
- [Unfinished 2026-12-08](unfinished-2026-12-08.md) — START HERE when resuming
- [Unfinished 2026-12-07](unfinished-2026-12-07.md) — older leftovers, Mac testing traps
- [Unfinished 2026-12-03](unfinished-2026-12-03.md) — older: issues the stopped workers did not finish, WIP commits, owed verification
- [Open work backlog](open-work-backlog.md) — older background backlog after 0.3.18 (shim worklists, resource gaps, process notes); read the 2026-12-03 leftovers first
- [1.7.10 missing shims](shim-gaps-1710-missing.md) — member-level worklist: legacy classes/members mods need that the shim lacks (ranked by mods)
- [1.7.10 stubbed shims](shim-gaps-1710-stubs.md) — members that are only empty stubs, to implement for real
- [1.12.2 missing shims](shim-gaps-1122-missing.md) — same, 1.12.2
- [1.12.2 stubbed shims](shim-gaps-1122-stubs.md) — same, 1.12.2
- [Vanilla resource gaps](resource-gaps-vanilla.md) — vanilla textures/models 1.12/1.7 mods name that 1.21.1 lacks (rename tables / template models to add)
- [1.20.1 support plan](1201-support-plan.md) — in-place remap lane (not shim), PortKit/RetroMod data imported, next steps
- [Issue-worker agents](issue-worker-agents.md) — parallelize issues with the issue-worker subagent (opusplan), not general-purpose/opus/sonnet; needs session restart if missing
- [Merge before usage runs out](merge-before-usage-runs-out.md) — gate+merge worker commits continuously with tools/dev/merge-workers.sh; workers commit per fix
- [Continue-working routine](continue-working-routine.md) — "continue working" = check all new issues/comments first; downloading test mods from any site is pre-approved
- [Batch worker verification](batch-worker-verification.md) — agents gate/test once per ~10 fixes (2026-12-04); lead merges several batches per gate (repeated 2026-12-03)
- [Archive branches](archive-branches.md) — unmerged work saved to origin under archive/ (2026-12-08)
