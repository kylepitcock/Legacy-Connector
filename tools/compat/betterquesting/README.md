# Import Better Questing 2.0.0 into FTB Quests 2101

Run the converter against an original book and its English language file. Use the item ID map from the localization resolver, the connector's retained item/metadata registry dump, full-stack selectors, a complete native item registry dump and the reviewed legacy-to-modern dimension list. Optional `--icons` accepts separately reviewed full-stack selectors for visuals. Optional `--ore-tags` takes `ore_name`, `native_tag` and `member_count` from the loaded pack; this enables the server-side BQ ore-dictionary predicate for populated native tags. The item exemplar and tag are both accepted, following the original Standard Expansion retrieval matcher. The dimension TSV uses `legacy_id` (an integer) and `modern_id` (a registered dimension key). Each output directory must be empty.

```sh
python tools/compat/betterquesting/convert.py \
  "$original/config/betterquesting/DefaultQuests.json" \
  "$original/resources/betterquesting/lang/en_us.lang" "$staging" \
  --item-map "$item_map" --retained "$retained_item_map" \
  --selectors "$stack_selectors" --registry "$native_items" --dimensions "$dimensions"
```

The output uses FTB chapter, quest, quest-link, checkmark, item, dimension, choice and all-table objects. Merge `minecraft/` into a fresh copy of the target pack, including the generated KubeJS startup script. Explicit BQ slot indices survive gaps and reordering. OR prerequisites use FTB’s minimum dependency count. Alternative task groups have optional native tasks and a required server-side custom task that checks for any completely satisfied group. Unplaced source quests share an invisible chapter so other quests can still depend on them. Counts above a stack’s limit use the FTB task or reward count field.

`objects.tsv` maps source quest, task and reward indices to FTB object IDs. `unresolved.tsv` preserves source data for predicates, icons and unconvertible rewards. A task waiting for item evidence cannot auto-complete. The converter keeps incomplete choice tables and item bundles unclaimable, so the reward can be fixed later under the same object ID. Rerun against updated registry evidence to pick up new mappings.

## Saved progress

Use Better Questing's `<world>/betterquesting/QuestProgress.json`, the exact original book and a graph produced by this converter. The team TSV needs `legacy_uuid`, `ftb_team_uuid` and `player_uuid`. Use the player's actual modern FTB team for shared progression and the original claimant's player UUID for individual rewards. If a source identity belongs to a party without a known individual claimant, leave the player column blank for review.

```sh
python tools/compat/betterquesting/import_progress.py \
  "$bq_progress" "$original/config/betterquesting/DefaultQuests.json" \
  "$staging" "$team_routes" "$progress_staging"
```

The importer writes new team files for a fresh target world's `ftbquests/` directory. It stages files in `pending-review/` if team routing, partial predicate data, or individual claim attribution still needs review. It preserves completed quests, individual claims, task completion and retrieval counts. BQ's dated records retain their epoch milliseconds. Undated BQ task completions use epoch millisecond 1 as a sentinel. Keep existing native save files when merging previously played teams. The importer targets a fresh destination and does not merge existing FTB progress or create FTB teams.

```sh
python -m unittest discover -s tools/compat/betterquesting
```

## 1.7.10 books

A 1.7.10 book stores item stacks with a numeric short ID (`id:2`) and a byte count (`Count:1`). `convert_1710.py` takes the same arguments as `convert.py` plus `--ids` (a TSV of `numeric_id` and `name`, from the same pack), rewrites those stacks to the 2.0.0 shape and runs the shared converter. Numeric IDs without a name stay unresolved in `unresolved.tsv`. The tests (`test_conversion_1710.py`) use a synthetic book; no 1.7.10 Better Questing jar or real quest book has been run through it, so the field layout beyond the stack encoding is unverified. Progress import (`import_progress.py`) is shared.

## Automatic conversion

With FTB Quests installed the layer converts `config/betterquesting/DefaultQuests.json` itself at server start (Java port in `src/main/java/org/kylepitcock/legacyconnector/compat/betterquesting`, see docs/wiki/Bridges.md). These Python tools stay as the reference implementation and as the way to import saved progress.
