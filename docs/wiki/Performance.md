# Performance

Back to [Home](Home.md).

Measured on 2026-10-25 (0.2.7 plus fixes) in a real client: NeoForge 1.21.1, a 640x360 window, render distance 8, vsync off, the
same seed and spot. Each setup ran three times, each with a fresh world:

| | No legacy mods | Thaumcraft 4 (with Baubles, bridged to Curios) |
|---|---|---|
| Heap in use after a full GC | 595, 600, 596 MB | 640, 633, 632 MB (about +38 MB) |
| Process private memory | 2831, 3334, 2844 MB | 2999, 3044, 2865 MB (same range) |
| Frames per second (30 s average) | 1038, 1181, 1494 | 960, 1463, 955 |
| Server tick time | 1.46, 1.68, 1.95 ms | 1.58, 1.82, 1.69 ms |
| Extra startup | none | about 5.5 s to load Thaumcraft (45 blocks, 153 items, 148 recipes) on every launch; translating the jar adds about 0.5 s on the first launch only (the result is cached) |

The only consistent difference is memory: Thaumcraft adds about 38 MB of heap. Frame rate and tick time vary more between
identical runs than between the two setups, so no cost shows at this resolution. The harness that takes these
measurements is part of Legacy Connector, so "no legacy mods" means Legacy Connector loaded with nothing to translate,
not a NeoForge install without it. Translation costs about 0.4 to 0.7 s per large jar (AgriCraft, Applied Energistics 2,
Botania) on first launch.

## 2026-11-18 1.12.2 bridge allocation pass

This pass keeps the 1.12.2 behavior but removes two repeated bridge allocations. `Entity.getEntityData()` now reuses the legacy view while the modern persistent `CompoundTag` is the same object, and replaces it when the backing tag changes. `EntityAITasks` reuses per-thread, bounded snapshot arrays and calls the task methods directly instead of allocating a collection copy and a method-reference adapter on every hosted-mob tick. Re-entrant callbacks still get an independent snapshot; registration changes made during a pass are not visited until the next pass.

The A/B run used JDK 21, NeoForge 21.1.258, the same copied world/configuration and four old jars (SRParasites 1.10.9, SRPExtra 1.9.8, SRP Cotesia 1.3.4h1 and GeckoLib 3.0.31), a seeded player, 6000 ticks, simulation/view distance 10 and 2209 loaded chunks. The baseline ran from a clean detached worktree; both runs completed and saved all three levels. JFR files are retained under `build/devtools/` as `perf-srp-baseline-census-7096.jfr` and `perf-srp-optimized-census-11792.jfr`.

In the server-thread allocation stacks, the baseline sampled about 38.0 MB of `NBTTagCompound` construction under `Entity.getEntityData()` and about 427.8 MB of weighted allocations through that method including its support objects; the optimized recording had no allocation sample under that method (JFR's weighted samples are diagnostic, not an exact byte counter). The AI recording also no longer showed the baseline's `ArrayList` construction under `EntityAITasks.onUpdateTasks` (about 4.2 MB sampled in that run). End-to-end tick time remained close and variable: in the comparable 40–110 s post-seed window the baseline averaged 10.05 ms and the optimized run 10.33 ms, so this run does not justify claiming a whole-server tick-speed percentage. The benefit is attributable to the targeted allocation paths; mod AI, pathfinding and entity population remain the dominant variable work.

The regression tests cover snapshot isolation during registration and re-entrant updates, persistent-view reuse and backing-tag replacement. The run still reports the pre-existing optional-mixin class warnings and the `srparasites:lodo` duplicate loot-pool warning in both A/B logs; this pass does not change those compatibility issues.

## Memory

Legacy views of modern objects (the `World` of a level, an entity's legacy `Entity`, a connection's `NetworkManager`, ...) are
cached per object so legacy code sees one object per modern one. The caches have weak keys, but each view holds its modern
object, so an entry never goes away on its own. Each switch below is a `perf.*` key in [Configuration](Configuration.md);
none duplicates FerriteCore or ModernFix (they work on modern block states, models, shapes and resources, not on these maps).

- `perf.releaseUnloadedLevels` (on): every client level left behind by a dimension change stayed in memory through its `World`
  view, entity views and tile views (all its chunks, entities and light data: tens of MB at render distance 8, over 100 MB at 16),
  and every integrated server of a closed singleplayer world through `MinecraftServer`, `Scoreboard` and `GameRules` views. The
  entries of a level are removed when `LevelEvent.Unload` has reached every other listener (legacy `WorldEvent.Unload`
  handlers have seen the view), those of a server after `ServerStoppedEvent`. Entity and tile views of an unloaded level are
  swept too (they used to be kept until the entity was removed, which never happens to a dropped client level). A released
  view stays the same object for anyone who holds it: asked for again (chunk unload events after the level's at shutdown), the
  released view comes back while it is held (weak reference), otherwise a new one, which compares equal (views compare by level).
- `perf.sweepRemovedPlayers` (on): player views were never swept (players change dimension in place, removed and revived in one
  call), so the old player of every death and respawn stayed. A player removed for another reason than a dimension change at two
  sweeps in a row (20 to 40 s) is swept.
- `perf.sweepDeadViews` (on): the 1.7.10 `NetworkManager` of a connection (holding its packet listener, player and on the client the
  level) is swept two sweeps after its channel closed; the modern container view of a legacy inventory once its block entity is
  removed or unloaded; the 1.12.2 view of a game block entity likewise.
- `perf.weakStackViews1122` (off): 1.12.2 keeps one live view per modern item stack, and every stack it ever viewed stayed in
  memory. With the switch on a view is held weakly unless it made capabilities (their providers may hold state that is not in the
  tag); tag changes still pending are held by the flush list. Off by default: a mod that keeps a tag compound without its stack
  and changes it later would see the change lost.
- `perf.releaseLoaderData` (on): the loader is an FML service whose classes live as long as the game. On a translation run it
  read the legacy hierarchy, method and field tables (about 3 MB of text per version, several times that as maps), MCP name tables
  and the class infos of every library class it linked against; they stayed for the whole session. They are dropped when
  discovery ends.

Profiles of an ATM10 client and server with about seven legacy mods (CPU samples, 2026-10-31) show the legacy layer in under
3% of the allocating frames of the render thread and under 0.5% on the server thread: the heap of such a pack is the modern
mods'. Heap histograms (`/spark heapsummary`) are what attributes the rest.

## World generation writes and per-tick work

- Blocks that a legacy generator writes into a chunk that does not exist yet are kept and placed during that chunk's own
  generation, as plain world-generation writes (no neighbour updates, no block-change hooks). Only writes into chunks that are
  already loaded go through `Level.setBlock` (in ATM10 Sable's per-block hook made that path about 3% of the server tick).
- The legacy `previousEquipment` copy that follows every `LivingUpdateEvent` wraps only equipment slots whose modern stack
  changed.

## Server tick switches

Profile data from ATM10 put the legacy layer at 8.6% of the server thread (event bridges, `LivingUpdateEvent` for every living
entity, tile entity tickers, view and block lookups). Each optimization below has its own `perf.<name>` key in
`config/legacyconnector.properties` (read once at startup, see [Configuration](Configuration.md)); all default to `true` because they
keep the legacy behaviour. They touch only Legacy Connector's own objects, so they do not overlap with Lithium/Canary/Radium,
ModernFix, C2ME, ServerCore, AI-Improvements or Clumps (those optimize vanilla code paths; none of them knows legacy hosts).

| Key | What it does | Why it is safe |
| --- | --- | --- |
| `perf.staticTileEntities` | A legacy tile entity host learns on its first tick whether its tile entity ticks and, if not, asks its chunk to drop its ticker (`StaticTickers`, `LevelChunkStaticTickerMixin` wraps `BlockState.getTicker` in `LevelChunk.updateBlockEntityTicker` for hosts only). Static legacy machines, cables, storage blocks and decorations then cost nothing per tick; vanilla's ticker wrapper did a ticking-range lookup, a profiler push and a block state check for each of them every tick. A tile entity whose class only has the shim's empty `updateEntity()` is never ticked either | 1.7.10 Forge added a tile entity to the ticking list only if `canUpdate()` returned true when it was added (decided once, as here); IndustrialCraft 2's rule (a tile that overrides `updateEntity()` ticks whatever `canUpdate()` says) is kept. 1.12.2 ticked only `ITickable` tile entities. A host whose tile entity changes (`setTileEntity`, a metadata change that refreshes it) gets its ticker back. A tile that crashed while ticking already stopped ticking; now its ticker goes too |
| `perf.blockLookupCache` | `BlockBridge.legacyBlock` kept the legacy block of each modern block in a map behind the bridge's lock, taken on every legacy `getBlock` on every thread (server and world generation threads queued on it). The answer now sits in a field on the modern block (`BlockSlotMixin`); only the first lookup per block takes the lock. The 1.7.10 metadata of a vanilla state sits on the state (`BlockStateSlotMixin`) | The answer for a modern block never changes once made (the map entries were never replaced); the field mirrors the map |
| `perf.itemLookupCache` | `ItemBridge.legacyOfModern` (every legacy view of a vanilla or modern-mod stack: equipment of every living entity each tick, DragonAPI's per-stack inventory events) read a concurrent map, about 1% of the ATM10 server thread as self time. The answer is kept on the modern item (`ItemSlotMixin`) with a generation number | The map is cleared whenever a legacy name is indexed; that bumps the generation, so an answer kept from before is never used |
| `perf.worldViewCache` | `World.mcc$wrap(level)` (every legacy block, tile and entity callback) looked the view up in a synchronized weak map. Real levels keep their view in a field (`LevelSlotMixin`); generation regions and other mods' copies of a level keep their own paths | The same view object the map holds |
| `perf.entityViewCache` | `EntityBridge.wrap(entity)` (every legacy event and callback of every entity each tick) read a weak-keyed concurrent map; the view is now kept on the entity (`EntitySlotMixin`) | Set wherever the map is set; the map still records all views for saving extended properties and sweeping |
| `perf.reuseBlockPos` | 1.7.10 `World.getBlock` and `getBlockMetadata` read through one `MutableBlockPos` per thread instead of allocating a `BlockPos` per call | Used only for one `getBlockState` of a chunk that is known to be loaded (no nested legacy code can run while the position is in use); vanilla passes mutable positions to `getBlockState` everywhere |
| `perf.hookOverrideCache` | Entity hosts ask "does the legacy class override hook X" every tick (`isPushedByWater`, `updateRidden`, `decreaseAirSupply`, `collideWithEntity`, ...); the cache built a string key and a capturing lambda per call. Now a per-class table compared by parameter arrays (`OverrideCache`), and the hot callers pass constant parameter arrays | Same answers, computed by the same hierarchy walk |

Checked and already cheap: the legacy event buses cache "has a listener for this event class" per class (cleared on register,
unregister and handler disabling), and every per-tick bridge (`EntityTickEvent`, `PlayerTickEvent`, `LevelTickEvent`, the DragonAPI
events) checks it before building a legacy event; legacy blocks are random-ticked only if `getTickRandomly()` is true (modern
chunk sections skip random ticks for sections without such blocks).

## World load

Measured from the log of an All the Mods 10 world creation (about 450 mods, 7 legacy 1.7.10 mods: Thaumcraft, Witchery and the Reika
mods). Creating the world took about 75 s from the data pack load to the spawn area: 33 s of data pack reload (141895 recipes, KubeJS),
4 s of server start, 33 s creating the 42 levels and 0.8 s for the spawn area. Legacy Connector's share and what was done about it:

- **Feature order cycle (fixed, not a switch).** ChromatiCraft registers one world generator twice. FML keeps generators in a set, so a
  second registration only changes the weight; the layer listed it twice, which put its placed feature twice into every biome. That is a
  feature order cycle in every dimension: vanilla's feature indexer fails and Biolith falls back to its resilient indexer, which dropped
  858 cycle edges caused by it (of 1412; the rest came from a modern mod) while the levels were created (18 s of indexing in total). The
  generator also ran twice per chunk. Now a generator is registered once and the biome modifier lists every generator once.
- `perf.lazyPackMetadata` (default on): the game opens every pack once just to read its metadata when it scans the pack repository, and
  the generated packs built all their files each time (the legacy data pack was built three times per world creation, 0.2 to 0.7 s each).
  The metadata-only open builds nothing now.
- `perf.biomeJarCache` (default on): every build of the legacy data pack read the vanilla biome templates and resolved about 150 vanilla
  and NeoForge biome tags from the jars again (about 0.4 s of the first build in ATM10: "Generated 22 legacy biome(s)", "Legacy biomes
  joined 7 biome tag(s)"). They are read once per session now.
- `perf.asyncBiomeSample` (default on): the diagnostic "Biome sample around spawn" (1089 biome source lookups, up to 0.1 s in ATM10)
  runs on a background worker after the server started instead of delaying the first ticks the joining player waits for.

The spawn area size is vanilla's game rule `spawnChunkRadius` (default 2; `/gamerule spawnChunkRadius 0` keeps no chunks loaded around
the spawn and makes "Preparing spawn area" almost instant); Legacy Connector does not change it. Chunk generation in parallel and faster
world generation are left to C2ME and friends.

## Legacy rendering on the client

Measured in ATM10 with the Reika mods (spark, 60 s of the render thread, before 0.3.11): Legacy Connector took 8.3% of the render thread, the pack
allocated about 1.3 GB/s and the render thread parked in `RenderContext.beginGui` (HUD overlay events) behind chunk-meshing threads that held the
one lock of the legacy render emulation. Since then:

- The emulated GL state is per thread (see [Rendering](Rendering.md)); the render thread takes no lock, chunk threads only one among themselves.
- No garbage per vertex or GL call: Tessellator and glBegin vertex arrays are reused between draws, quads go to the buffer without a corner array, a
  draw looks its render buffer up once, the emulated GL calls build their display-list action only while a list is compiling (they built a lambda
  per call), `glRotate`/`glTranslate` use no temporary matrices, captured block quads are stored in flat arrays, and particles draw without a copy
  of their list per frame.
- Display lists stay compiled: found by id without boxing, their draws keep the assembled quads and normals.
- Wrappers are reused: `ItemStack.mcc$wrap` hands back the view it made for the same modern stack (a per-thread table of 64), and the legacy
  item of a vanilla or modern-mod item comes from a lock-free cache instead of a synchronized lookup.
- Event bridges build nothing nobody listens to: the legacy event bus answers "anyone listening?" and finds its listeners without allocating
  (it built a capturing lambda per post), HUD overlay Pre, Post and Text events are each built only when a listener receives that kind,
  `RenderLivingEvent` work is skipped unless listened to, and DragonAPI's reflective events no longer copy their constructor's parameter types per post.
- Tile entity renderers are culled by distance and bounding box as in 1.7.10.

## Client memory and frame time switches

Each has a `perf.*` key in `config/legacyconnector.properties` (see [Configuration](Configuration.md)). Those on by default draw the same pixels;
none replaces what Sodium, Embeddium, Iris, ImmediatelyFast, EntityCulling, ModernFix, FerriteCore, MoreCulling or Flywheel do (they work on
vanilla and modern content; these work on what the legacy layer generates).

| Key | Default | What it does | Expected effect |
| --- | --- | --- | --- |
| `perf.shareBlockModels` | on | A 1.7.10 block got one generated model per metadata value (`_m0` .. `_m15`), baked 16 times even when all were the same; identical ones are written once and the variants name the first. 1.12 variant models with the same parent and textures are shared the same way | About 2 KB of baked quads and JSON per duplicate; with 1500 legacy blocks, most drawing all values alike, 20-30 MB of heap and a shorter model bake |
| `perf.shareItemModels` | on | Legacy subtype items (`mod:name_N`) and block items whose model files are identical keep one baked model after baking. An `item/generated` model of a 16x16 icon is a few hundred quads | 20-50 KB per duplicate item model. Off by itself with ModernFix (dynamic resources bake models on demand) |
| `perf.packSpill` | on | The generated resource and data packs live as long as the resource manager (the whole session); each file's bytes move to one scratch file (unlinked while open, removed with the process) on its first read and are read back from it later | Every generated model, blockstate, recolored texture and translated recipe leaves the heap: 10-50 MB in large packs. Any I/O failure keeps the bytes in memory |
| `perf.cacheTextureLocations` | on | A legacy mod texture location remembers the modern location it binds | In ATM10 (spark `kMioCFEa5y`) `TextureLocations.modern` was 0.11% of the render thread, from Thaumcraft's eldritch renderers binding their textures per frame |
| `perf.cullLegacyParticles` | on | Legacy particles whose renderer is a built-in one (the default quad, the vanilla particle classes) are skipped when a box around them is outside the view frustum (1.7.10 drew all of them) | Proportional to particles behind the camera; Thaumcraft's and Reika's swarms |
| `perf.cullModParticles` | off | The same for particles drawn by mod code, with a wider box | Beams and rings drawn from a particle outside the view could vanish |
| `perf.particleSetting` | on | 1.7.10's `GameSettings.particleSetting` follows the vanilla option (All 0, Decreased 1, Minimal 2): mods that check it spawn fewer particles, as they did in 1.7.10 | Only with Decreased or Minimal |

Without a switch (always on, no behaviour change): the legacy particle pass returns at once when no legacy particle is alive (it set up its state
and flushed the buffer source every frame: 0.14% of the render thread in ATM10 with Sodium's fully buffered source), the 1.12 default particle
quad is written without new arrays per particle and frame, and the missing-texture check of each bind no longer locks a map bin.

Not done: identical textures under different names stay separate atlas sprites (sharing them would rewrite every model and icon that names them);
GUI renders of legacy item renderers are not cached (a renderer's output can depend on time or NBT, which cannot be detected reliably).
ModernizedTextures and LegacySprites keep their own PNG caches for reloads.


## Load time

Every phase of the legacy load logs a `[LegacyConnector/Perf]` line (per phase and per mod over 50 ms; the 1.12.2 asset translation logs its own).
Costs found with a Flight Recorder profile of a 12-mod server start (Thaumcraft, Witchery, DragonAPI, ChromatiCraft, RotaryCraft, ReactorCraft, ElectriCraft,
AbyssalCraft, Atum, The Midnight, LLibrary, Forgelin) and removed without a switch (no behaviour change):

- Package merge (`SplitPackageResolver`): a launch whose merged library and stripped jars exist reads no class at all; building them is parallel per jar, and a
  stripped jar is a byte copy of the translated jar with the shared classes deleted in place (no inflating and deflating of the resources). Cold: 9 s -> 1.2 s.
- `VanillaFlattening.item` runs each (legacy name, damage) through the data fixers (about a millisecond each; Thaumcraft's crafting scan asks for thousands). The
  answers are kept in `.legacyconnector/vanilla-items-<data version>.txt`. Thaumcraft's pre-initialization 4.3-5.2 s -> 0.3 s once the file exists.
- 1.12.2 asset translation: existence checks of mod resources and parsed model JSON are cached by path for the translation run (each check walks the
  class loader's modules, which grows with the pack's mod count). 5.4 s -> 1.2 s in the test set.

## Measuring and baselines

Tools (headless, no client): `./gradlew runServerSubTest -PsubTestDir=<dir> -Pjfr=<file.jfr> -PmsptLog=100 -PmemoryLog` records the whole server self test with Java
Flight Recorder (profile settings) and logs "MSPT over N ticks" lines (mean, p50, p99, max, heap) and the heap every 10 s; `GRADLE_EXTRA="-Pjfr=... -PmsptLog=100"
tools/dev/verify.sh <suite>` does the same through a regression suite (cold cache each time). `java tools/dev/perf/JfrLayer.java <file.jfr> [top]` summarises a recording
per thread group by the layer's own frames (top frame in the layer, inclusive entry point and who calls it, allocation, GC, monitor contention);
`tools/dev/perf/jfr_report.py` does the same through `jfr print --json`, which does not finish on recordings of 15 MB and more. Raw summaries live in
`tools/dev/perf/baselines/` (no .jfr files in git); the ranked list is `tools/dev/agent-tasks/perf-hotspots.md`.

Baseline of 2026-11-17 (Windows, JDK 21, `-Xmx6G`, 700 ticks of self test; the machine ran other workers' servers at the same time, so times are noisy,
sampled shares and allocation are not). Suites: `mixed` = Thaumcraft, Baubles, CodeChickenCore/Lib, Witchery, Traincraft (1.7.10) + SRParasites (1.12.2); `cofh1201` = CoFH Core (1.20.1).

| | mixed, cold cache | mixed, warm cache | cofh1201, cold | cofh1201, warm |
|---|---|---|---|---|
| Translation | 19 s of the launch (6 jars; Traincraft 11 s, CodeChickenCore 6 s) | none (cache hit) | 1.6 s | none |
| Launch to "Done" line | 50 s (Done 5.4 s after server start) | 81 s (contended machine; Done 25.7 s, then 9.6 s on the next run) | 65 s | 43 s |
| Mod load phases (construction + preInit + init + postInit) | 8.4 s (Thaumcraft preInit 6.4 s, builds the vanilla-items file) | 12 s (contended) | n/a | n/a |
| Server MSPT, first 100 ticks (self tests start) | mean 87 ms, p99 775 | mean 94, p99 535 | mean 8.1, p99 90 | mean 6.9, p99 79 |
| Server MSPT, steady state (last 300 ticks) | mean 0.7 to 1.9 ms | 1.3 to 2.3 | 0.4 to 0.6 | 0.5 to 0.6 |
| Heap after load (memory log) | 1.0 to 1.2 GB | 1.0 to 1.4 GB | 0.55 GB | 0.8 GB |
| Heap after GC (JFR), last / max | 841 / 1644 MB | 957 / 1530 MB | 521 / 555 MB | n/a |
| GC | 126 collections, 1.3 s pauses, max 51 ms | 115, 1.0 s, max 49 ms | 79, 0.57 s, max 62 ms | n/a |
| Sampled allocation, server thread | 14.4 GB | 14.1 GB | 1.05 GB | n/a |
| Sampled allocation, all threads | 53 GB (loading 16 GB) | 35 GB | n/a | n/a |
| JFR CPU samples (20 ms), server thread / all | 948 / 5063 | 1091 / 6384 | 78 / n/a | n/a |

After the fix of 2026-11-17 (1.12.2 registries hand out one cached immutable `getValues()` list per change instead of copying the registry per call: `EntityList.getKey`,
`newEntity`, `getID` scanned and copied the entity registry for every call a mod made per entity per tick; `EntityList.getKey` answers from a per-class cache; `ResourceLocation.toString`
is cached):

| `mixed`, server thread | before (cold / warm) | after (cold / warm) |
|---|---|---|
| CPU samples | 948 / 1091 | 845 / 774 (-11% / -29%) |
| Sampled allocation | 14.4 / 14.1 GB | 6.9 / 7.2 GB (-52% / -49%) |
| MSPT of the heavy windows (ticks 100 to 400), mean | 23.7, 30.6, 17.2 ms (cold); 28.2, 36.0, 17.7 (warm) | 18.3, 25.6, 8.8 (cold); 15.6, 22.0, 9.4 (warm) |
| `Registries1122$Reg.getValues` share of server CPU / allocation | 20.7% / 49.3% | below 0.3% / below 0.5% |
| Behaviour metrics (`verify.sh mixed`) | PASS | PASS (blocks_ok 973, placement 348/349, items 2186, blocks 503, entities 768 content, alive 539 vs 521) |

## Load-time round of 2026-11-22

Measured on a shared Windows machine (other workers' servers ran at the same time, so wall-clock numbers vary by tens of percent; JFR sample counts are steadier). Suites `tc4`, `mixed`, `atm9-1201-stable` (20 Forge 1.20.1 mods), headless server self test, JFR (`-Pjfr`).

| Fix | Before | After |
|---|---|---|
| Structure NBT scan (`StructureNbtConverter1201`) read through a synchronized `DataInputStream`, tag names built as Strings; datagen name regexes (`Datagen1201`) run per instruction owner; keyword-package renames recomputed per reference | cold translation threads of `atm9-1201-stable`: 361 CPU samples, loader phase 7.0 s | 223 samples (-38%), loader phase 4.4 s |
| Every legacy jar was SHA-256 hashed on every launch (cache names, mod set). Digests now persist in `.legacyconnector/jar-digests.txt` by path, size and mtime; misses are hashed in parallel | `mixed` warm loader phase 5.1 s (about 1.8 s of it hashing 6 jars; grows with the pack) | 1.1 to 1.3 s (three runs) |
| `VanillaFlattening.initBlocks` ran the data fixers for 4096 legacy block ids on every launch; kept in `.legacyconnector/vanilla-blocks-<data version>.txt` | 953 to 1138 ms | 19 to 29 ms |
| Flattened item names were saved only after a 1.7.10/1.12.2 mod loaded, so a 1.20.1-only pack re-ran the data fixers every launch; also saved at shutdown | `atm9-1201-stable` warm, loading threads 462 CPU samples | 334 samples |

Found but not changed: `VillageAdditions` (worldgen, owned elsewhere) calls `ChunkGenerator.getFirstOccupiedHeight` several times per candidate building (about 5% of worker CPU in `mixed`, 2% in `tc4`); the coremod transformers' own ASM parsing under `LegacyCoreModTransformers.apply` (serialized, about 10% of cold translation CPU); `preventCollisions` parses every class twice (peer scan and translation, about 7%); the warm jar inspection (`LegacyJarInspector`) re-reads jars (about 0.5 s for 20 jars). The server tick in the self test is vanilla chunk save and noise (`PalettedContainer.pack`, surface rules), not the layer.
