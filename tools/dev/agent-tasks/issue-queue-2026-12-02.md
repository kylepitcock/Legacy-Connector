# Issue queue (2026-12-02)

Dispatch list for `issue-worker` subagents (`isolation: worktree`). Exactly 4 workers (user, 2026-12-02): give them more issues instead of
adding workers. Every issue updated recently is covered. Mark batches `[running]` / `[done <sha>]`. The lead merges
(`tools/dev/merge-workers.sh --push`) and comments on the issues.

1. [running] **1.4.7 Forestry, AE, Xycraft, Railcraft**: #382, #359, then #327, #323.
2. [running] **BuildCraft, then LOTR / 1.20.1 / 1.7.10 leftovers**: #329, then #370 (LOTR dimension), #396, #367, #335, #394, #293.
3. [running] **1.12.2 Thermal, Kindred and more**: #311, #113, the see-through chest in the Thermal screenshots (user-spotted, not reported),
   then #284, #315.
4. [running] **TFC, 1.7.10 Firerik**: #340, then #337, #338.

Lead: [done b8fe052a8] #393 SkyFactory 4 (off-thread particle atlas allocation aborted the JVM); not run with the pack yet.
Closed as completed, not to be worked on (user, 2026-12-02): #339, #348, #366, #380.

Left over, take on later: follow-ups of the above in a client (headless Docker), #393 with Matter Overdrive in a client.
