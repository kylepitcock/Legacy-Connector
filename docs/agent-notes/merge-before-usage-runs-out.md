---
name: merge-before-usage-runs-out
description: Keep worker fixes landing on master continuously (gate + merge as they are committed) so nothing is stranded on branches when usage runs out
metadata:
  type: feedback
---

When running parallel issue workers, gate and merge their committed work into master quickly and continuously, not only when a worker finishes; workers commit each fix as soon as it passes `tools/dev/gate.sh`.

**Why:** the user said (2026-12-01) "make sure that you quickly gate and merge when usage runs out". On 2026-12-01 three finished fixes from the day before were found stranded on unmerged branches (fix-147-round2 etc.), so reporters retested without them.

**How to apply:** `tools/dev/merge-workers.sh --push <branch>...` (scratch branch, gate, fast-forward master only if it passes) on all running worker branches whenever any worker reports or messages, and before ending a turn. Tell every new worker in its prompt to commit per fix. Related: [[issue-worker-agents]].
