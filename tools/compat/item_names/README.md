# Item identity evidence for 1.12.2 to 1.21.1

The evidence tables contain names observed on registered items. They are inputs to the localization matcher for pack scripts and quests. Run the probes in disposable copies of the source and target packs, both set to English (US), with the pack's normal resources and configuration.

## Original Forge client

Build the small client-only mod with a JDK that supports targeting Java 8. The classpath is the original Forge 1.12.2 universal jar. From the repository root, use a temporary directory for the class files.

```sh
mkdir -p "$probe_dir/classes"
javac --release 8 -cp "$forge_universal_jar" -d "$probe_dir/classes" tools/compat/item_names/LegacyItemNames.java
jar cf "$probe_dir/legacyitemnames.jar" -C "$probe_dir/classes" .
```

Place the jar in the source copy’s mods directory and add `-Dlegacyconnector.itemNameDump=/absolute/path/legacy-runtime.tsv` to that client's JVM arguments. The parent directory must exist. The probe enumerates creative stacks for items declaring subtypes and the default stack for other items, using the 1.12.2 item code at load completion. A world is unnecessary. It records damage values, stack display names, and the stack’s legacy translation key when the translated value agrees with the displayed name. NBT-bearing stacks and damageable items are marked explicitly. A mod that throws while enumerating its stacks is recorded in the client log.

## NeoForge client

After the client resource reload completes, run the diagnostic JS in a Legacy Connector control session. The file contains the output of the current client registry and language.

```sh
bash tools/dev/js.sh -f tools/compat/dump_native_item_names.js > native-runtime.tsv
```

The dump includes one row per registered item ID, including item forms of blocks. The active client may also contain translated mods. The matcher's provider map determines which namespaces may supply replacements. Only a plain translation without format arguments or sibling text is a usable default-stack name. An item which throws, needs extra data or returns a literal still has a registry row for validation.

## Produce matching inputs

```sh
python3 tools/compat/extract_item_names.py \
    --inventory replacement-inventory.tsv --new-jars "$native_mods" \
    --legacy-runtime legacy-runtime.tsv --native-dump native-runtime.tsv --out evidence
```

`--inventory` uses the TSV columns `Disposition`, `Original jar`, `Legacy ids` and `Native artifact`. Mark replacement rows `native`. A native jar that declares a single mod supplies that namespace. With multiple declared mods, a matching original mod ID is used. Review ambiguous routes in `providers-review.tsv`. Pass a TSV containing `legacy_provider` and `modern_provider` columns via `--extra-providers` to authorize a split or renamed namespace.

If the original client cannot be run, pass `--legacy-dump path/to/config/AppliedEnergistics2/items.csv --old-jars "$legacy_mods"` instead of `--legacy-runtime`. This fallback accepts the minimal two-column AE2 export. It can read untranslated key values from the original en_us language files. The optional `--resources` and `--vanilla-legacy-jar` inputs add the old pack's language overrides and vanilla keys. An explicit damage suffix in this CSV identifies AE2's subtype export path. A default stack without a suffix gives no evidence about wear. Repeated identities and conflicting names are withheld for review. A dump produced by hosted legacy mods may omit providers which failed to initialize.
