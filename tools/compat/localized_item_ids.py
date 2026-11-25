#!/usr/bin/env python3
"""Resolve legacy item stacks to native item IDs using pack-local evidence (see --help)."""
import argparse
import csv
import json
import re
import tempfile
import unicodedata
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path


NAME_FIELDS = ("translation_key", "display_name", "locale", "source", "provider")
OUTPUT = ("legacy_id", "metadata", "modern_id", "status", "method", "candidates",
          "locale", "display_names", "legacy_providers", "modern_providers",
          "legacy_evidence", "modern_evidence", "override_reason", "stack_kinds")
RESOURCE = re.compile(r"[a-z0-9_.-]+:[a-z0-9/._-]+")
FORMAT_CODE = re.compile(r"§[0-9a-fk-or]", re.IGNORECASE)
PLACEHOLDER = re.compile(r"%(?:\d+\$)?[-+#0,(]*\d*(?:\.\d+)?[A-Za-z]|\{\d+\}")
UNTRANSLATED = re.compile(r"(?:item|tile|block)\.[\w.\-/]+\.[\w.\-/]+")
STACK_KINDS = {"variant", "plain", "damageable", "nbt", "unknown"}
WILDCARDS = {"*", "32767", "-1"}


def rows(path, fields):
    with Path(path).open(encoding="utf-8-sig", newline="") as stream:
        reader = csv.DictReader(stream, delimiter="\t", strict=True)
        if not reader.fieldnames or not set(fields).issubset(reader.fieldnames):
            raise ValueError(f"{path}: expected columns {', '.join(fields)}")
        for row in reader:
            if None in row or any(row[key] is None for key in fields):
                raise ValueError(f"{path}:{reader.line_num}: wrong number of columns")
            yield row


def stack_key(legacy_id, metadata):
    if not RESOURCE.fullmatch(legacy_id):
        raise ValueError(f"Invalid legacy item ID: {legacy_id!r}")
    meta = str(metadata)
    if meta in WILDCARDS:
        return legacy_id, meta
    if not re.fullmatch(r"[0-9]+", meta) or int(meta) > 32767:
        raise ValueError(f"Invalid metadata for {legacy_id}: {meta!r}")
    return legacy_id, str(int(meta))


@dataclass(frozen=True, order=True)
class Name:
    provider: str
    locale: str
    key: str
    display: str
    source: str

    @classmethod
    def read(cls, row):
        if not all(row[field].strip() for field in ("provider", "locale", "source")):
            raise ValueError(f"Item evidence needs a provider, locale and source: {row}")
        return cls(row["provider"], row["locale"].lower(), row["translation_key"],
                   row["display_name"], row["source"])

    def label(self):
        # Preserve case, punctuation, digits and accents (e.g. Co and CO are different).
        plain = " ".join(FORMAT_CODE.sub("", self.display).split())
        if plain == self.key or UNTRANSLATED.fullmatch(plain) or PLACEHOLDER.search(plain):
            return ""
        return unicodedata.normalize("NFC", plain)


def labels(names, locale):
    return {name.label() for name in names if name.locale == locale and name.label()}


def evidence(names, locale):
    return [{"provider": n.provider, "key": n.key, "label": n.display, "source": n.source}
            for n in sorted(names) if n.locale == locale]


def metadata_problem(meta, kinds):
    if meta in WILDCARDS:
        return "wildcard_metadata"
    if "nbt" in kinds:
        return "needs_nbt_conversion"
    if meta != "0" and "damageable" in kinds:
        return "needs_durability_conversion"
    if meta != "0" and kinds != {"variant"}:
        return "unverified_metadata_variant"
    return ""


def resolve(legacy_file, modern_file, providers_file, overrides_file=None, locale="en_us"):
    """Yield one row per legacy ID and metadata. Overrides require verified, in-scope IDs."""
    locale = locale.lower()
    scopes = defaultdict(set)
    stack_scopes = defaultdict(set)
    for row in rows(providers_file, ("legacy_provider", "modern_provider")):
        if not row["legacy_provider"] or not row["modern_provider"]:
            raise ValueError(f"Empty provider in replacement policy: {row}")
        item, meta = row.get("legacy_id", ""), row.get("metadata", "")
        if item or meta:
            if not item or not meta:
                raise ValueError(f"A stack-specific provider route needs both an item and metadata: {row}")
            key = stack_key(item, meta)
            if key[1] in WILDCARDS:
                raise ValueError(f"A stack-specific provider route must be concrete: {row}")
            stack_scopes[key, row["legacy_provider"]].add(row["modern_provider"])
        else:
            scopes[row["legacy_provider"]].add(row["modern_provider"])

    def allowed_providers(key, names):
        return {p for n in names for p in scopes[n.provider] | stack_scopes.get((key, n.provider), set())}

    legacy = defaultdict(set)
    kinds = defaultdict(set)
    for row in rows(legacy_file, ("legacy_id", "metadata", *NAME_FIELDS)):
        key = stack_key(row["legacy_id"], row["metadata"])
        legacy[key].add(Name.read(row))
        kind = row.get("stack_kind") or "unknown"
        if kind not in STACK_KINDS:
            raise ValueError(f"Invalid stack_kind for {key}: {kind!r}")
        kinds[key].add(kind)

    modern = defaultdict(set)
    by_label = defaultdict(set)
    for row in rows(modern_file, ("native_id", *NAME_FIELDS)):
        item_id = row["native_id"]
        if not RESOURCE.fullmatch(item_id):
            raise ValueError(f"Invalid native item ID: {item_id!r}")
        name = Name.read(row)
        modern[item_id].add(name)
        if name.locale == locale and name.label():
            by_label[name.provider, name.label()].add(item_id)

    overrides = {}
    if overrides_file:
        for row in rows(overrides_file, ("legacy_id", "metadata", "modern_id", "reason")):
            key = stack_key(row["legacy_id"], row["metadata"])
            allowed = allowed_providers(key, legacy.get(key, ()))
            target = row["modern_id"]
            if (key not in legacy or not row["reason"].strip()
                    or (target and (metadata_problem(key[1], kinds[key])
                                    or not any(n.provider in allowed for n in modern.get(target, ()))))):
                raise ValueError(f"Override needs a known concrete stack, in-scope target and reason: {row}")
            if key in overrides:
                raise ValueError(f"Duplicate override for {key}")
            overrides[key] = target, row["reason"]

    # Even a unique native label can collapse distinct old variants with the same name.
    # Compare all eligible pairs before emitting any automatic match.
    candidates = {}
    claimants = defaultdict(set)
    for key, names in legacy.items():
        allowed = allowed_providers(key, names)
        old_labels = labels(names, locale)
        ids = {i for p in allowed for label in old_labels for i in by_label[p, label]}
        candidates[key] = (allowed, old_labels, ids)
        if not metadata_problem(key[1], kinds[key]):
            claimed = {overrides[key][0]} if key in overrides else ids
            for item_id in claimed:
                claimants[item_id].add(key)

    for key, names in sorted(legacy.items()):
        allowed, old_labels, ids = candidates[key]
        owners = {n.provider for n in names}
        target = reason = ""
        status = "unresolved"
        if key in overrides:
            target, reason = overrides[key]
            if target:
                status, method = "resolved", "reviewed_override"
            else:
                method = "reviewed_hold"
        elif problem := metadata_problem(key[1], kinds[key]):
            method = problem
        elif len(owners) != 1:
            status, method = "ambiguous", "conflicting_legacy_providers"
        elif not allowed:
            method = "no_replacement_provider"
        elif not old_labels:
            method = "no_localized_legacy_name"
        elif len(old_labels) != 1:
            status, method = "ambiguous", "conflicting_legacy_names"
        elif not ids:
            method = "no_matching_native_name"
        elif len(ids) != 1:
            status, method = "ambiguous", "multiple_native_items"
        else:
            candidate = next(iter(ids))
            if labels(modern[candidate], locale) != old_labels:
                status, method = "ambiguous", "conflicting_native_names"
            elif len(claimants[candidate]) != 1:
                status, method = "ambiguous", "multiple_legacy_items"
            else:
                status, method, target = "resolved", "unique_localization", candidate

        considered = ids | ({target} if target else set())
        yield dict(legacy_id=key[0], metadata=key[1], modern_id=target, status=status, method=method,
                   candidates=sorted(considered), locale=locale, display_names=sorted(old_labels),
                   legacy_providers=sorted(owners), modern_providers=sorted(allowed),
                   legacy_evidence=evidence(names, locale),
                   modern_evidence={i: evidence(modern[i], locale) for i in sorted(considered)},
                   override_reason=reason, stack_kinds=sorted(kinds[key]))


def write_map(output, **inputs):
    # Compute and validate the whole result before replacing an existing mapping.
    result = list(resolve(**inputs))
    output = Path(output)
    with tempfile.NamedTemporaryFile(mode="w", encoding="utf-8", newline="", dir=output.parent,
                                     prefix=output.name + ".", delete=False) as stream:
        temporary = Path(stream.name)
        try:
            writer = csv.DictWriter(stream, fieldnames=OUTPUT, delimiter="\t", lineterminator="\n")
            writer.writeheader()
            for row in result:
                writer.writerow({k: json.dumps(v, ensure_ascii=False, separators=(",", ":"))
                                 if isinstance(v, (dict, list)) else v for k, v in row.items()})
            stream.close()
            temporary.replace(output)
        finally:
            temporary.unlink(missing_ok=True)


def read_resolved(path):
    """Read the shared map for recipe/quest tools. Lookup by (legacy_id, integer_metadata)."""
    result = {}
    seen = set()
    for row in rows(path, OUTPUT[:4]):
        key = stack_key(row["legacy_id"], row["metadata"])
        if key in seen:
            raise ValueError(f"{path}: duplicate stack {key}")
        seen.add(key)
        if row["status"] == "resolved":
            if key[1] in WILDCARDS or not RESOURCE.fullmatch(row["modern_id"]):
                raise ValueError(f"{path}: invalid resolved stack {key}")
            result[key[0], int(key[1])] = row["modern_id"]
    return result


def resolve_stack(mapping, legacy_id, metadata, *, has_nbt):
    """Lookup one concrete stack. The caller must distinguish omitted/default damage from a wildcard."""
    if has_nbt or metadata is None:
        return None
    item_id, meta = stack_key(legacy_id, metadata)
    if meta in WILDCARDS:
        return None
    return mapping.get((item_id, int(meta)))


def selector_key(legacy_id, metadata, typed_tag):
    """BQ's suffixes carry NBT types. Match the entire compound, including its value types."""
    if metadata is None or not isinstance(typed_tag, dict):
        return None
    item, meta = stack_key(legacy_id, metadata)
    if meta in WILDCARDS:
        return None
    return item, int(meta), json.dumps(typed_tag, ensure_ascii=False, sort_keys=True,
                                       separators=(",", ":"), allow_nan=False)


def read_stack_selectors(path):
    """Read reviewed whole-tag matches. Each target has the components the native stack needs."""
    selectors = {}
    for row in rows(path, ("legacy_id", "metadata", "legacy_tag", "modern_id", "components", "reason")):
        key = selector_key(row["legacy_id"], row["metadata"], json.loads(row["legacy_tag"]))
        components = json.loads(row["components"])
        if (key is None or key in selectors or not RESOURCE.fullmatch(row["modern_id"])
                or not isinstance(components, dict) or any(not RESOURCE.fullmatch(k) for k in components)
                or not row["reason"].strip()):
            raise ValueError(f"{path}: invalid stack selector {row}")
        selectors[key] = row["modern_id"], components
    return selectors


def resolve_tagged_stack(selectors, legacy_id, metadata, typed_tag):
    """Return a native ID/component pair only for a reviewed exact (ID, damage, NBT) identity."""
    return selectors.get(selector_key(legacy_id, metadata, typed_tag))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy", required=True, help="TSV: legacy_id, metadata, " + ", ".join(NAME_FIELDS) + ", stack_kind")
    parser.add_argument("--modern", required=True, help="TSV: native_id, " + ", ".join(NAME_FIELDS))
    parser.add_argument("--providers", required=True, help="TSV: legacy_provider, modern_provider")
    parser.add_argument("--overrides", help="Review TSV: legacy_id, metadata, modern_id, reason")
    parser.add_argument("--locale", default="en_us", help="Comparison language on both sides (default en_us)")
    parser.add_argument("--output", required=True, help="Destination TSV for recipe and quest migration")
    args = parser.parse_args()
    try:
        write_map(args.output, legacy_file=args.legacy, modern_file=args.modern,
                  providers_file=args.providers, overrides_file=args.overrides, locale=args.locale)
    except (OSError, ValueError, csv.Error) as exc:
        parser.exit(2, f"localized_item_ids: {exc}\n")


if __name__ == "__main__":
    main()
