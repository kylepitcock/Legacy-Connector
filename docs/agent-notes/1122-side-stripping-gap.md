---
name: 1122-side-stripping-gap
description: 1.12.2 jars are not side-stripped at all (SideOnlyStripper only knows the 1.7.10 annotation); enabling it naively adds hundreds of link errors
metadata:
  type: project
---

Found 2026-11-03 by the orphan-lambda task: `loader/.../transform/SideOnlyStripper` only recognises `cpw/mods/fml/relauncher/SideOnly` (1.7.10), while 1.12.2 mods use `net/minecraftforge/fml/relauncher/SideOnly`, so 1.12.2 jars keep all client-only members on a dedicated server and the new orphan-lambda removal never runs for them. Teaching the stripper the 1.12.2 annotation removed 6,084 members over 116 jars and raised unresolved links from 54 to 354 (kept code still references the removed client members), so it was reverted.

**Why:** a dedicated server can hit class-resolution errors from client-only code that 1.12.2 mods never stripped (1.12.2 relied on FML's own side stripping).

**How to apply:** if 1.12.2 server stability becomes a topic, make 1.12.2 stripping its own task: recognise the 1.12.2 annotation AND handle dangling references (strip or stub the calling code, or leave members that kept code references), then re-measure with the probe (`tools/compat/probe.py`, compare unresolved counts before/after). Do not just add the annotation to the matcher. Related: [[shim-completeness-goal]].
