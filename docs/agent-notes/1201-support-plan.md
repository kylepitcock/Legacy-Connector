---
name: 1201-support-plan
description: Plan/findings for Forge 1.20.1 mod support, derived from PortKit (MIT-style free license, author agreed) and RetroMod
metadata:
  type: project
---

User asked (2026-11-04) to add Forge 1.20.1 mod support, using the PortKit jar as reference (author agreed to reuse; credit in THIRD_PARTY_NOTICES.md). Decompile with Vineflower from the gradle cache.

**Finding:** 1.20.1 must NOT use the shim/relocation model of 1.7.10/1.12.2 (`LegacyVersion.RELOCATED_ROOTS`): MC class names are mostly the same in 1.21.1. It needs an in-place remap lane: SRG(m_/f_) -> Mojang names, Forge -> NeoForge packages (tables in `loader/src/main/resources/legacyconnector/forward/1.20.1/`), per-hop API rename tables (RetroMod chains one VersionShim class per version hop), plus adapters for real API changes (data components, networking payloads, capabilities, registries, mods.toml -> neoforge.mods.toml).

**Done:** rename tables imported (307/308 event rows valid vs NeoForge 21.1.235); offline `BytecodeCheck` (ASM Analyzer) in checkLegacyMod.
**Next:** SRG->Mojang data (MCPConfig 1.20.1 tsrg + Mojang mappings, downloadable), jar detection for Forge 1.20.1 (META-INF/mods.toml, MC 1.20.1), remap stage, then probe with Modrinth 1.20.1 mods.

**Why:** roadmap is now 1.7.10 -> 1.12.2 -> 1.20.1 -> 1.16.5 -> 1.2.5 (user, 2026-11-04); CLAUDE.md, README, wiki, store pages and the site tabs were updated. See also docs/wiki/Legacy-1.20.1-Estimate.md.
