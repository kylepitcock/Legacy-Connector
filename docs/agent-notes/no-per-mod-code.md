---
name: no-per-mod-code
description: Prefer generic legacy-API fixes; mod-specific fixes allowed only when no umbrella fix works and the mod is popular
metadata:
  type: feedback
---

Default: make old mods work by implementing/synthesizing the legacy MC/Forge API in the shim, bridges, or loader synth (loader/.../synth).

Updated by user 2026-10-16: if a problem cannot be fixed with an umbrella (generic) fix, mod-specific fixes are allowed. Keep them to a minimum and reserve them for popular mods where the fix is worth it.

**Why:** User's goal is "drop a random old mod in and it works near seamlessly", like Sinytra Connector, but popular mods justify targeted fixes when generic ones fail.
**How to apply:** Try a generic fix first; only then add a mod-specific one, isolated (own class/section, clearly labelled, keyed by mod id) so it is easy to find and remove. Related: [[project-roadmap]].
