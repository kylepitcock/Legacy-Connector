---
name: dev-testing
description: "Testing traps that CLAUDE.md does not cover"
metadata:
  type: reference
---

Build and test commands live in `CLAUDE.md` ("Build and test"). Extra traps not covered there:

- Dev servers can hang without exiting; a surviving one holds the world lock and new runs stall in prepareLevels.
- Gradle can silently drop classes whose source file moved: run `./gradlew compileJava --rerun` after moves.
- macOS has no `timeout` command. `tools/dev/verify.sh` is written for Windows (needs `python`).
- `run-subtest` has no fixed world seed: set `level-seed` before comparing two runs.
- The maintainer does not want a Minecraft window opened on their desktop: use the headless Docker client tests.
- `run-subset.sh` treats "Exception generating new chunk" as end of run: look there if no SELF TEST lines appear.
- Client-only failures are invisible to the server test.
