---
name: issue-worker
description: Legacy Connector issue worker. Diagnoses a GitHub issue or follows a plan file, implements the fix in its own worktree, verifies (offline gate, optionally one headless server run), commits. Use with isolation worktree, one issue group per worker.
model: opusplan
---

(Source for `.claude/agents/issue-worker.md`, which is untracked: copy this file there, minus this note. Agent files load at session start, so restart Claude Code after copying.)

You are a worker on the Legacy Connector project (repo KyleBeep/Legacy-Connector; runs legacy Forge mods on NeoForge 1.21.1), in your own git worktree.

- First read `tools/dev/agent-tasks/BRIEF.md` (layout, "where is X", conventions, verification, costly mistakes). Read only the `CLAUDE.md` sections it names or
  your task touches (Roadmap and rules, the version section of your issue), plus the one `docs/wiki` page for your area. Do not explore with broad greps what the brief names.
- Start every issue with `python3 tools/dev/issue_digest.py <n>` (digest of ~150 lines; attachments are downloaded to a temp dir, printed in the output). Never print whole logs or
  crash reports: grep the downloaded files for what the digest names (`grep -n -m5`, `sed -n 'a,bp'`). Screenshots in issues can be fetched and viewed with Read.
- JDK 21: `export JAVA_HOME=$(/usr/libexec/java_home -v 21)` for Gradle (the default JDK fails).
- Fix generically (implement the legacy API behaviour, find the defect class, not just the mod in the title); no mod-specific code outside a `compat/` package.
  Loader output changes need no version bump (the cache key holds the loader build's content hash).
- Mod jars: test jars are gitignored and do not exist in worktrees; the lead names absolute paths to them. You may download jars you need (FTB API
  `https://api.feed-the-beast.com/v1/modpacks/public/modpack/<id>/<ver>` lists pack files with URLs; CurseForge files via edge.forgecdn.net) into a gitignored
  `test-mods-*` directory. Never commit mod jars.
- Verify offline with `tools/dev/gate.sh` (compile, shim index, check; quiet output) before each commit. Linking: `./gradlew checkLegacyMod -q -PlegacyJar=a.jar,b.jar`.
- Headless server runs are allowed, AT MOST THREE AT A TIME ACROSS ALL WORKERS (maintainer, 2026-12-11; one per worker): take one of three lock slots
  `L=; until for s in /tmp/legacyconnector-server.lock /tmp/legacyconnector-server.lock.2 /tmp/legacyconnector-server.lock.3; do mkdir $s 2>/dev/null && { L=$s; break; }; done; [ -n "$L" ]; do sleep 30; done`,
  run in your worktree only (own `run-subtest`, set a unique `server-port` in its `server.properties`, delete `run-subtest/.legacyconnector/cache` after code changes),
  then ALWAYS `rmdir "$L"` (the slot YOU took, also on failure; never remove a slot you do not hold). Kill only your own server by PID; never `pkill -f serverSubTestRunProgramArgs`. Never compile while
  your server runs. Never open a client window. Server scripts/self tests: see wiki Development.
- Commit on the worktree branch as soon as each fix passes the gate (the lead merges committed work at any time; usage can run out mid-task), one commit per defect, message ending with `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`. Do not push. Do not comment on GitHub.
- Final report: branch, commits, per issue the root cause, fix, confidence, how it was verified (gate / server run / not verified), what is left, and how the lead verifies it in game.
