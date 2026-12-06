"""Convert a 1.7.10 Better Questing book to FTB Quests 2101.

A 1.7.10 book differs from the 2.0.0 layout `convert.py` reads only in how item stacks are written: vanilla 1.7.10
`ItemStack.writeToNBT` stores a numeric short item ID (`id:2`) and a byte count (`Count:1`), where later versions write
the registry name (`id:8`) and an int count (`Count:3`). This script rewrites a 1.7.10 book into the 2.0.0 shape (given a
numeric-ID to registry-name table taken from the same world or pack) and then runs the shared converter, so the object IDs,
slot indices, reports and KubeJS output are exactly those of `convert.py`.

    python tools/compat/betterquesting/convert_1710.py DefaultQuests.json en_US.lang OUT --ids ids.tsv \
        --item-map ... --retained ... --selectors ... --registry ... --dimensions ...

`ids.tsv` has the columns `numeric_id` and `name` (for example `1<TAB>minecraft:stone`; blocks and items share the 1.7.10 ID space).
Stacks whose numeric ID has no row keep the placeholder name `legacy_id:<n>`, which the shared converter reports as unresolved
(missing registered item) instead of guessing. Stacks that already carry `id:8` are left alone, so a book saved by a newer
Better Questing that still uses format 2.0.0 converts unchanged.
"""
import argparse
import csv
import json
from pathlib import Path

import convert

ACCEPTED_FORMATS = {"2.0.0"}


def load_ids(path):
    if path is None:
        return {}
    with path.open(encoding="utf-8", newline="") as data:
        return {int(row["numeric_id"]): row["name"] for row in csv.DictReader(data, delimiter="\t")}


def is_stack(value):
    return isinstance(value, dict) and ("id:2" in value or ("id:8" in value and "Count:1" in value))


def normalize_stack(stack, ids, missing):
    if "id:2" in stack and "id:8" not in stack:
        number = stack.pop("id:2")
        name = ids.get(number)
        if name is None:
            missing.add(number)
            name = f"legacy_id:{number}"
        stack["id:8"] = name
    if "Count:1" in stack and "Count:3" not in stack:
        stack["Count:3"] = stack.pop("Count:1")
    return stack


def normalize(node, ids, missing):
    """Rewrite every 1.7.10 stack below `node` in place and return it."""
    if isinstance(node, dict):
        if is_stack(node):
            normalize_stack(node, ids, missing)
        for value in node.values():
            normalize(value, ids, missing)
    elif isinstance(node, list):
        for value in node:
            normalize(value, ids, missing)
    return node


def convert_book(data, ids):
    """Return the normalized book and the numeric IDs without a name."""
    if data.get("format:8") not in ACCEPTED_FORMATS:
        raise ValueError(f"Unsupported Better Questing format {data.get('format:8')!r}; expected one of {sorted(ACCEPTED_FORMATS)}")
    missing = set()
    return normalize(data, ids, missing), missing


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    for arg in ("book", "language", "output"):
        parser.add_argument(arg, type=Path)
    parser.add_argument("--ids", type=Path, help="numeric_id, name TSV for the 1.7.10 item ID space")
    parser.add_argument("--ore-tags", type=Path)
    parser.add_argument("--icons", type=Path)
    for arg in ("item-map", "retained", "selectors", "registry", "dimensions"):
        parser.add_argument("--" + arg, type=Path, required=True)
    args = parser.parse_args()
    if args.output.exists() and any(args.output.iterdir()):
        parser.error("Use an empty staging directory for the converted book")
    data, missing = convert_book(json.loads(args.book.read_text(encoding="utf-8")), load_ids(args.ids))
    if missing:
        print(f"warning: {len(missing)} numeric item IDs have no name in --ids and stay unresolved: {sorted(missing)}")
    language = dict(line.split("=", 1) for line in args.language.read_text(encoding="utf-8-sig").splitlines()
                    if "=" in line and not line.startswith("#"))
    names = convert.StackNames(args.item_map, args.retained, args.selectors, args.registry, args.icons)
    dimensions = {int(r["legacy_id"]): r["modern_id"] for r in convert.tsv(args.dimensions)}
    ores = {r["ore_name"]: r["native_tag"] for r in convert.tsv(args.ore_tags) if int(r["member_count"]) > 0}
    convert.Book(data, language, names, dimensions, ores).write(args.output)


if __name__ == "__main__":
    main()
