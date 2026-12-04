# DJ2 wildcard dependency ordering audit

The DJ2 client log from 2026-12-04 recorded UniDict failing its Industrial Foregoing integration because the laser entry array was null. UniDict declares `required-after:wanionlib@[1.12.2-2.5,);after:*`; Industrial Foregoing requires TeslaCoreLib, which has further ordering dependencies. The wildcard is needed to place UniDict after ordinary mods in the same version family.

An offline audit extracted each discovered mod's generated `META-INF/legacyconnector/legacy-mods.json` metadata from the local translated-jar cache, matching the client log's discovery entries on version, legacy ID, and main class. All 232 entries matched, with no missing or ambiguous metadata. A lightweight Java harness compiled the actual `LegacyMods.java` from the control and candidate revisions, supplied those records in logged discovery order, and used minimal host stubs. The alias lookup was an identity function; the control's resulting order matched all 232 IDs in the observed log exactly.

| Zero-based position | Control `2ce96048c` | Candidate `47197afff` |
| --- | ---: | ---: |
| WanionLib | 140 | 137 |
| UniDict | 141 | 228 |
| TeslaCoreLib | 209 | 205 |
| Industrial Foregoing | 210 | 206 |

The candidate emitted no cycle warning for this graph. This establishes the changed ordering on the observed records; it is not a full-pack runtime test and does not prove that the integration completes in the full pack. Neither mod jars nor extracted metadata are included in this repository. Local evidence from this audit is in `/tmp/dj2-graph-harness/` and `/tmp/dj2-graph-records.json`; it is transient.

A separate reduced headless test used the original DJ2 UniDict, WanionLib, Industrial Foregoing, TeslaCoreLib, Forgelin, Mekanism and RedstoneFlux jars and copied pack config, plus the same read-only observer in each run. Both control and candidate happened to load Industrial Foregoing before UniDict, so the control did not reproduce the original failure. In the candidate, the observer ran before UniDict and saw 256 non-null laser groups and 3,510 entries; after the lifecycle, 1,297 entry stack references had changed and all 3,510 entries remained. Both servers saved and exited. This supports execution of the real integration callback, but does not establish the semantic correctness of each replacement.
