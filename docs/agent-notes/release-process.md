---
name: release-process
description: "Nightly and stable release channels; versioning"
metadata:
  type: feedback
---

The release process is in `CLAUDE.md` ("Releases"): nightly builds publish automatically on pushes to master; stable releases run from the Release workflow only when the maintainer asks or enough verified work has accumulated. Pre-1.0 routine releases bump the PATCH; MINOR is for milestones. `mod_version` in gradle.properties is bumped by hand after a release.
