---
name: unfinished-2026-12-03
description: "PICK UP HERE: leftovers after the four workers were stopped on 2026-12-05 (WIP branches, leads, owed verification, replies posted)"
metadata:
  type: project
---

2026-12-05 run (queue `tools/dev/agent-tasks/issue-queue-2026-12-05.md`): the user stopped all four workers about 16:35 local; all finished commits and PR #406 are on master (5297e4b58), issues with fixes were replied to.

## WIP branches (not merged, never gated)
- `wip-w2-1205`: LaunchClassLoader findClass parent fallback and 1.12.2 `instanceof LaunchClassLoader` (SkyFactory 4 #393: Integrated Dynamics/Tunnels, Compact Machines, OpenComputers). Needs gate + SF4 server run; findClass affects coremods of all versions.
- `wip-w3-1205`: #143 attempt (does not fix it), modern creative tab dump, temporary TEMPBREAK probes for #292/#403/#112 (revert before merge).

## Leads
- #310 Jacketed Wire recipe has a cover in the centre slot; #382 Forestry Sawmill logs; #329 CraftingStations finds 0 stations in the client (try -PneiDump).
- #394 charms creative tab (use the wip-w3 tab dump); #292 IC2 Classic cable drop (harvest path in LegacyBlockAdapter); #143 Ars Magica `icons` array null.
- #315 mammoth trunk: 1.12.2 MobHost1122 does not forward playAmbientSound to legacy playLivingSound.
- #345 cookie ore; #383 Jade/creative search; #322 billboard fix and bloom not client-verified.
- #295 config toggles slow/stuck, worldgen speed. #92 Vampirism, #397 PortalGun not root-caused.
- Not worked: #103 #132 #308 #152 #106 #128 #336 #375 #10 #156 #282 #219 #250 #124 #75 #78 #135 #136.

## Verification owed
Nothing from this run was confirmed in a client except #322 model particles; many commits only passed the lead's gate. Run `tools/dev/verify.sh`.

## Other
`legacy/1.7.10/instance-arrays.txt` has an old uncommitted leading-space change in the main checkout, left alone. Related: [[continue-working-routine]], [[merge-before-usage-runs-out]].
