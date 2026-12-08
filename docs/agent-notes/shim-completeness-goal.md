---
name: shim-completeness-goal
description: "Goal set by the user - make as many legacy shims as possible fully work (no missing classes/members, no empty stubs); the probe's gap list is the worklist"
metadata:
  type: project
---

The user wants the legacy shims (1.7.10 and 1.12.2 first) to become COMPLETE wherever possible: every class and member a real mod references should exist and really work, not be absent (the mod throws) or an auto-generated empty stub (links, does nothing). The link probe (`tools/compat/probe.py`, `missing_report.py`) is how progress is measured; the current worklist is [[shim-gaps-from-probe]].

**Why:** "Ready to test" on the compatibility site is only honest if stubs are real implementations, and the user cares about the share of mods that fully work. The user also said (2026-11-03) to write the missing/stubbed shims into memory for exactly this purpose.

**How to apply:** when picking work, prefer the highest-payoff gaps from [[shim-gaps-from-probe]] (a missing class used by many mods, or a stub member on a core class like Minecraft/Item/Entity), implement it generically in the shim (never per mod, see [[no-per-mod-code]]), then re-run the probe and update the numbers (the site shows the regression/fix diff per run). Re-generate the gap list after meaningful shim work; delete fixed entries.
