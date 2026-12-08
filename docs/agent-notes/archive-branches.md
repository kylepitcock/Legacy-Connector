---
name: archive-branches
description: "Unmerged branches saved to origin under archive/ on 2026-12-08"
metadata:
  type: reference
---

Unmerged local branches were pushed to origin as `archive/<name>` for the handoff. They are unfinished or superseded, not gated, and some content may already be on master in another form: compare before merging.

- `archive/luna-adv` (7 commits, 2026-12-03): Bound repeated inventory criterion failure logging
- `archive/luna-combined` (14 commits, 2026-12-06): Merge branch 'luna/gui-unlit-no-depth' into HEAD
- `archive/luna-fix` (5 commits, 2026-12-05): Defer particle atlas setup until sprite stitch
- `archive/pj-all` (22 commits, 2026-11-16): ci: build mod on every update
- `archive/pj-all2` (21 commits, 2026-12-06): Fix Caerula Arbor game rule registration
- `archive/port/paojiao-1122-shim` (1 commits, 2026-11-30): WIP 1.12.2 shim
- `archive/tinkers-1710-full` (1 commits, 2026-12-06): Note that no native Tinkers' Construct 1.21.1 exists, so the full Tinkers bridge cannot be built yet
- `archive/wip-w3-1205` (2 commits, 2026-12-05): WIP diagnostics: modern creative tab contents in the tab self test (#394); temporary TEMPBREAK probes for IC2 Classic cables (#292), lightsaber slab names (#403) and ProjectE shears (#112)
- `archive/worktree-agent-a193e7924449a8c01` (1 commits, 2026-12-03): WIP W3 (2026-12-03): unfinished work saved when the workers were stopped; not gated, not verified, do not merge as is
- `archive/worktree-agent-a7c8fc3b1818b3e0c` (1 commits, 2026-12-03): WIP W2 (2026-12-03): unfinished work saved when the workers were stopped; not gated, not verified, do not merge as is
- `archive/worktree-agent-ac5b90ed4d7d15b62` (1 commits, 2026-12-03): WIP W1 (2026-12-03): unfinished work saved when the workers were stopped; not gated, not verified, do not merge as is

## Merge attempt, 2026-12-08: nothing merged

- Already on master or empty: `luna-combined`, `luna-fix`, the three `worktree-agent-*` branches, and in substance `luna-adv`.
- `pj-all` is an older copy of the Palladium KubeJS support that master has under `compat/`.
- `pj-all2`: the Palladium commits are on master. `0509599fc` no longer passes its tests (test compile). `102005b76`, `b05e3b9c7`, `9276a4340` pick cleanly but each fails its own test (glow render type, enchantment key equality, call rewrite not applied). Worth porting by hand.
- `tinkers-1710-full` is superseded by the Modern Foundry bridge. `port/paojiao-1122-shim` conflicts with newer resource reload code. `wip-w3-1205` holds temporary debug probes.
