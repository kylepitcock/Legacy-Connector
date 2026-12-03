# Issue queue (2026-12-03)

Continuation of `issue-queue-2026-12-02b.md`; master at 0fcba13e1 (nightly 0.5.4-nightly.215). Four `issue-worker` subagents, lists in priority order
(new reporter comments of 2026-12-03 first). Only issues that still need a code fix; issues closed as completed are not worked on.

## W1: 1.2.5 to 1.6.4 [running]
New comments: #382 (farm block recipe shows in JEI, does not craft), #359 (items put in an ME system lose NBT: potions), #357 (trees still on top of
trees; /locate structure finds nothing), #329 (Autocrafting / Advanced Crafting Table JEI uses), #327 (tank partial). Then #323, #310, #312, #328, #388.

## W2: 1.12.2 tech and content [running]
Uncommitted leftover of the last W2 first. New comments: #393 (SkyFactory 4 singleplayer search empty), #311 (Cache shows no content), #397 (portals
do not appear; only if logs have arrived). Then #398, #293, #113, #340, #342, #125, #89, #92, #284, #114.

## W3: 1.7.10 [running]
#394, #370, #245, #324 (what was not fixed on 12-02), #338, #147, #150, #143, #112, #144, #107, #105, #103, #132, #268, #308, #152, #106, #128, #154, #344.

## W4: 1.20.1, 1.12.2 space and visuals [running]
New comment: #396 (game does not load on nightly.215). Uncommitted leftover of the last W4. Then #335, #383, #376, #337, #336, #375, #315, #345, #316,
#252, #295, #247, #309, #303, #322, #10, #156.

## Stopped on the maintainer's request (2026-12-03, about 11:00)

All finished commits are merged (master 814c901c0). No final reports: which listed issues were finished is only visible from the commits. Unfinished,
ungated edits are WIP commits on local branches (cherry-pick, finish and verify; never merge as is):
- W1 `worktree-agent-ac5b90ed4d7d15b62` 0b97da1a6: RenderBlocks, SpriteSheets147 (#327)
- W2 `worktree-agent-a7c8fc3b1818b3e0c` c1977fc1e: LegacyResourceConverter, Assets1122, Jei1122Bridge
- W3 `worktree-agent-a193e7924449a8c01` 1c5f11155: ShimLinker + NarrowerFieldLinkTest, RenderPlayer, BiomeGenTaiga
- W4: nothing uncommitted

Server verification of today's fixes was mostly not reported back. #143 was tried and reverted.
