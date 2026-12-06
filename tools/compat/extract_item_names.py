#!/usr/bin/env python3
"""Prepare localization resolver inputs from Forge 1.12.2 and NeoForge 1.21.1 item observations.

Read with the same en_us pack language settings on both sides. A legacy registry name
without a damage suffix in the CSV represents a default stack (metadata zero). Multiple
names for one ID/damage, e.g. NBT variants, are withheld from automatic matching. No item registry
entries or metadata numbers are inferred from a model, language file or recipe.
"""
import argparse
import csv
import re
import tomllib
import zipfile
from collections import defaultdict
from pathlib import Path

LEGACY_FIELDS = ("legacy_id", "metadata", "translation_key", "display_name", "locale", "source", "provider", "stack_kind")
NATIVE_FIELDS = ("native_id", "translation_key", "display_name", "locale", "source", "provider")
MOD_PAIR_FIELDS = ("legacy_provider", "modern_provider")
ITEM = re.compile(r"([a-z0-9_.-]+:[a-z0-9_./-]+)(?::(\d+))?\Z")
UNTRANSLATED = re.compile(r"(?:item|tile|block|fluid|entity|material)\.[^\s]+|[^\s]+\.name")


def write_table(path, header, rows):
    with path.open("w", encoding="utf-8", newline="") as stream:
        out = csv.writer(stream, delimiter="\t", lineterminator="\n")
        out.writerow(header)
        out.writerows(rows)


def table(path):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def declared_mods(path):
    with zipfile.ZipFile(path) as jar:
        if "META-INF/neoforge.mods.toml" not in jar.namelist():
            return set()  # Wrapper jars need a reviewed route to an embedded native mod.
        desc = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8-sig"))
        return {mod["modId"] for mod in desc["mods"]}


def provider_pairs(inventory, mod_dir):
    pairs = {("minecraft", "minecraft")}
    review = []
    for row in inventory:
        if row["Disposition"] != "native":
            continue
        filename = row["Native artifact"]
        ids = declared_mods(mod_dir / filename)
        for namespace in filter(None, (raw.strip() for raw in row["Legacy ids"].split(","))):
            if namespace in ids:
                pairs.add((namespace, namespace))
            elif len(ids) == 1:
                pairs.add((namespace, next(iter(ids))))
            else:
                review.append((namespace, filename, ", ".join(sorted(ids))))
    return pairs, review


def add_language(strings, lines, source):
    for line in lines:
        key, sep, value = line.partition("=")
        if sep and key and value and not key.startswith("#"):
            strings[key][value].add(source)


def load_languages(inventory, mod_dir, vanilla_jar, resources):
    """Index exact language keys. Conflicting definitions cannot supply a resolved label."""
    strings = defaultdict(lambda: defaultdict(set))
    jars = [(mod_dir / row["Original jar"]) for row in inventory if row["Disposition"] == "native"]
    if vanilla_jar:
        jars.append(vanilla_jar)
    for path in jars:
        with zipfile.ZipFile(path) as jar:
            for name in jar.namelist():
                if re.fullmatch(r"assets/[^/]+/lang/en_us\.lang", name, re.IGNORECASE):
                    add_language(strings, jar.read(name).decode("utf-8-sig", "replace").splitlines(),
                                 f"{path.name}!{name}")
    if resources:
        for path in resources.glob("*/lang/en_us.lang"):
            add_language(strings, path.read_text(encoding="utf-8-sig").splitlines(),
                         f"resources/{path.relative_to(resources)}")
    return strings


def legacy_rows(path, allowed, strings):
    names = defaultdict(lambda: defaultdict(list))
    variants = set()
    with path.open(encoding="utf-8-sig") as stream:
        if stream.readline().strip() != "Mod:Item:MetaData, Localized Name":
            raise ValueError(f"{path}: expected AE2's Mod:Item:MetaData, Localized Name header")
        for line_no, line in enumerate(stream, 2):
            # AE2 writes raw strings, not quoted CSV fields. Commas inside names are data.
            id_meta, sep, text = line.rstrip("\n\r").partition(", ")
            match = ITEM.fullmatch(id_meta)
            if not match or not sep:
                raise ValueError(f"{path}:{line_no}: invalid item dump row")
            item = match.group(1)
            ns = item.split(":", 1)[0]
            if ns in allowed:
                identity = (item, int(match.group(2) or 0))
                names[identity][text].append(line_no)
                if match.group(2) is not None:
                    variants.add(identity)
    rows, conflicts = [], []
    for (item, meta), texts in sorted(names.items()):
        if len(texts) > 1 or any(len(lines) > 1 for lines in texts.values()):
            for text, lines in sorted(texts.items()):
                conflicts.append((item, meta, text, f"{path.name}:{lines[0]}"))
            rows.append((item, meta, "", "", "en_us", f"{path.name}:{next(iter(texts.values()))[0]}", item.split(":")[0], "nbt"))
            continue
        value, lines = next(iter(texts.items()))
        evidence = f"{path.name}:{lines[0]}"
        key, label = "", value
        if value in strings:
            key, label = value, ""
            translations = strings[key]
            if len(translations) == 1:
                label, sources = next(iter(translations.items()))
                evidence += ";" + ";".join(sorted(sources))
        elif UNTRANSLATED.search(value):
            # A shim may render a missing translation key, even as part of a composite name.
            key = value if UNTRANSLATED.fullmatch(value) else ""
            label = ""
        kind = "variant" if (item, meta) in variants else "unknown"
        rows.append((item, meta, key, label, "en_us", evidence, item.split(":")[0], kind))
    return rows, conflicts


def runtime_legacy_rows(path, allowed):
    """An untagged, uniquely named stack is the only representative safe to match."""
    stacks = defaultdict(list)
    for row in table(path):
        item = row["legacy_id"]
        namespace = item.split(":")[0]
        if not ITEM.fullmatch(item) or item.count(":") != 1 or row["provider"] != namespace:
            raise ValueError(f"Bad legacy registry identity: {item}")
        if row["locale"] != "en_us":
            raise ValueError(f"Unexpected legacy locale for {item}")
        if namespace not in allowed:
            continue
        meta = int(row["metadata"])
        kind = row["stack_kind"]
        if kind not in {"variant", "plain", "damageable", "nbt", "unknown"}:
            raise ValueError(f"Unrecognized stack kind: {kind}")
        stacks[item, meta].append(row)
    rows, conflicts = [], []
    for (item, meta), group in sorted(stacks.items()):
        representative = dict(group[0])
        evidence = {(r["translation_key"], r["display_name"], r["stack_kind"]) for r in group}
        if len(evidence) > 1 or representative["stack_kind"] == "nbt":
            for key, label, kind in sorted(evidence):
                conflicts.append((item, meta, label, representative["source"]))
            representative.update(translation_key="", display_name="", stack_kind="nbt")
        rows.append(tuple(representative[k] for k in LEGACY_FIELDS))
    return rows, conflicts


def native_rows(path):
    rows = {}
    for row in table(path):
        item = row["native_id"]
        if not ITEM.fullmatch(item) or item.count(":") != 1 or row["provider"] != item.split(":")[0]:
            raise ValueError(f"Bad native item registry identity: {item}")
        if row["locale"] != "en_us":
            raise ValueError(f"Unexpected locale for {item}: {row['locale']}")
        if item in rows:
            raise ValueError(f"Duplicate native registry identity: {item}")
        rows[item] = tuple(row[f] for f in NATIVE_FIELDS)
    return sorted(rows.values())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--inventory", type=Path, required=True,
                        help="TSV with Disposition, Original jar, Legacy ids and Native artifact columns")
    parser.add_argument("--old-jars", type=Path, help="source of .lang files for the CSV importer")
    parser.add_argument("--new-jars", type=Path, required=True)
    parser.add_argument("--vanilla-legacy-jar", type=Path)
    parser.add_argument("--resources", type=Path, help="optional old pack resources/<namespace>/lang/ root")
    source = parser.add_mutually_exclusive_group(required=True)
    source.add_argument("--legacy-dump", type=Path, help="AE2 minimal items.csv fallback")
    source.add_argument("--legacy-runtime", type=Path, help="output of LegacyItemNames from the original Forge client")
    parser.add_argument("--extra-providers", type=Path, help="additional reviewed legacy_provider/modern_provider routes")
    parser.add_argument("--native-dump", type=Path, help="output of dump_native_item_names.js after resource loading")
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    inventory = table(args.inventory)
    pairs, review = provider_pairs(inventory, args.new_jars)
    if args.extra_providers:
        for route in table(args.extra_providers):
            pairs.add((route["legacy_provider"], route["modern_provider"]))
    allowed = {old for old, new in pairs}
    if args.legacy_runtime:
        legacy, conflicts = runtime_legacy_rows(args.legacy_runtime, allowed)
    else:
        if not args.old_jars:
            parser.error("--legacy-dump requires --old-jars")
        strings = load_languages(inventory, args.old_jars, args.vanilla_legacy_jar, args.resources)
        legacy, conflicts = legacy_rows(args.legacy_dump, allowed, strings)
    native = native_rows(args.native_dump) if args.native_dump else None
    args.out.mkdir(parents=True, exist_ok=True)
    write_table(args.out / "providers.tsv", MOD_PAIR_FIELDS, sorted(pairs))
    write_table(args.out / "providers-review.tsv", ("legacy_provider", "jar", "declared_mod_ids"), sorted(review))
    write_table(args.out / "legacy.tsv", LEGACY_FIELDS, legacy)
    write_table(args.out / "conflicts.tsv", ("legacy_id", "metadata", "observed_name", "source"), conflicts)
    if native is not None:
        write_table(args.out / "modern.tsv", NATIVE_FIELDS, native)


if __name__ == "__main__":
    main()
