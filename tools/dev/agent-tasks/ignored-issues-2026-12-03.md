# Older issues with points that were ignored or never fixed (audit of all 95 open issues, 2026-12-03)

Added to the running worker lists of `issue-queue-2026-12-03.md`. "Ignored" = a reported point nobody fixed or followed up, although we are not waiting
for the reporter.

## Ignored or unfixed, not in any list before

| Issue | Left over | Worker |
|---|---|---|
| #124 Roguelike Dungeons | reporter 11-16: all chests empty (coordinates, seed given), rooms cut off, second floor missing; we replied "still open" and never returned | W1 |
| #75 Thaumcraft golems | liquid, essentia, lumber, use, sort, fish cores untested; black spots on golems | W1 |
| #78 Thaumcraft tools | sanity checker display, thaumium tool abilities | W1 |
| #135 ChromatiCraft | Lexicon GUI, research progression untested | W1 |
| #136 ElectriCraft / ReactorCraft | fuel processing past the processor, turbine placement, GUIs | W1 |
| #151 Fisk's Superheroes | suit arms animate, player arms do not (we called it a generic defect, never done) | W3 |
| #168 EnderIO 1.7.10 | unpainted painted wall / fence gate items magenta | W3 |
| #318 Galacticraft 1.7.10 | faint oxygen mask tab icon; player preview misplaced in the extended inventory | W3 |
| #381 Cavern II | portal blocks have missing textures; white screen flash; ItemOreCompass throws on the server (promised, never reported) | W2 |
| #183 Electroblob's Wizardry | spell names missing, block textures missing, spell not shown in the workbench, darkening effect, wizard AI (also #148 follow-up) | W2 |
| #133 AbyssalCraft, #134 The Midnight | own list of untested survival features; #134 synchronous chunk generation | W2 |
| #392 Engineers Workshop Reborn | global upgrade cannot be inserted; asked for details, reproduce it ourselves | W2 |
| #178 / #184 TF2 stuff | bosses and names, cosmetics and their GUI, Australium, MvM boss spawning, contracts button, white flamethrower, remaining weapons | W4 |
| #158 Scape and Run Parasites | magenta fragment at the relay tower base, relay_controller_dummy drawn as stone | W4 |
| #289 Candy World | cookie ore, swimming sound, break animation, gummy mob spawning unverified (with #345) | W4 |
| #282 Wolf Armor, #219 Jujutsu craft, #250 Epic Core API | fixes never run with the real mod; download and check | W4 |

## Waiting for the reporter (not assigned)

#167 #177 #191 #302 #307 #320 #325 #331 #332 #378 #379 #384 #391

## Closed as completed with a later problem report: reopened on the maintainer's word

| Issue | Left over | Worker |
|---|---|---|
| #292 IC2Classic 1.7.10 | quantum helmet effects, cable drops and shocks, mod explosions, fertilizer, boat turning, quiet sounds, graphics | W3 |
| #233 IC2Classic 1.12.2 | fails in preInit (`Block.getTranslationKey()` on a null block) | W2 |
| #371 I Wanna Skate 1.20.1 | skateboard item render `NoSuchMethodError` renderToBuffer through Citadel's model class | W4 |

Not reopened: #165 (same report is open as #293), #248 (the reporter's last comment confirms the fix; their remaining point, JEI "uses" also listing
how an item is obtained, goes to W1), #8 (screenshots from 0.0.9; no reply since the 0.1.1 retest request), #148 (tracked in #183), #82 (tracked in #295).

## Closed as not planned by the reporter before any reply

#373 (Mists of RioV 1.7.10: plants everywhere), #374 (Realm of Vytra 1.12.2: see-through mobs, Ender Staff projectile has no collision).
