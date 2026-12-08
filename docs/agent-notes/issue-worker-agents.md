---
name: issue-worker-agents
description: "Parallelize issue work with the issue-worker subagent (model opusplan), never general-purpose/opus/sonnet workers"
metadata:
  type: feedback
---

Parallelize GitHub issue work with subagents of type `issue-worker` (definition `.claude/agents/issue-worker.md`, untracked, `model: opusplan`; source text in `tools/dev/agent-tasks/issue-worker.md`), one issue group per worker, `isolation: worktree`. Do not use general-purpose workers or an opus/sonnet model override for this.

**Why:** the user said (2026-12-01) "the issue worker agents should be using the opusplan agent, not opus or sonnet".

**How to apply:** if `issue-worker` is missing from the Agent tool's types (agent files load only at session start), say so and ask the user to restart instead of substituting another type. Server runs across workers are serialized with the lock dir `/tmp/legacyconnector-server.lock` (rules in the agent file). The user wants every new and unresolved issue covered by a worker; the dispatch list is `tools/dev/agent-tasks/issue-queue-2026-12-01.md` (keep its [running]/[done] marks current). See [[open-work-backlog]].
