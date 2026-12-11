#!/usr/bin/env python3
"""Compaction of docs/data/mods.json: one entry per (mod, Minecraft version, source, mod version), the newest, and one spelling per mod.

Every probe / corpus / client run appends entries, so the file kept exact repeats and old results beside new ones (the site then showed the
old result when it was the more common one). Scripts that write mods.json call compact(data) before writing:
  * entries with the same normalised name, Minecraft version, source ("" = the maintainer's hand-written entries) and mod version collapse into the
    newest one (by date; on the same date the one later in the file);
  * names that differ only in spelling ("Ender IO" / "EnderIO", "Modular UI" / "ModularUI", "TreeCapitator" / "Treecapitator") get the most
    frequent spelling (a spelling with a space wins a tie), so the site shows one name.
usage: compact_mods.py [mods.json] [--dry-run]     (compacts the file in place)
"""
import collections, json, pathlib, re, sys

DATA = pathlib.Path(__file__).resolve().parents[2] / "docs" / "data" / "mods.json"


def norm(s):
    return re.sub(r"[^a-z0-9]+", "", str(s or "").lower())


def key(e):
    return (norm(e.get("name")), e.get("mc", "1.7.10"), e.get("source") or "", str(e.get("version") or "").strip())


def compact(data):
    """Compacts data["mods"] in place; returns (entries removed, names unified)."""
    mods = data["mods"]
    spellings = collections.defaultdict(collections.Counter)
    for e in mods:
        spellings[norm(e.get("name"))][e.get("name")] += 1
    canon = {n: max(c.items(), key=lambda kv: (kv[1], " " in kv[0], kv[0]))[0] for n, c in spellings.items()}
    unified = 0
    for e in mods:
        c = canon[norm(e.get("name"))]
        if e.get("name") != c:
            e["name"] = c
            unified += 1
    newest = {}
    for i, e in enumerate(mods):
        k = key(e)
        if k not in newest or (e.get("date") or "", i) >= (mods[newest[k]].get("date") or "", newest[k]):
            newest[k] = i
    keep = set(newest.values())
    removed = len(mods) - len(keep)
    data["mods"] = [e for i, e in enumerate(mods) if i in keep]
    return removed, unified


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    path = pathlib.Path(args[0]) if args else DATA
    data = json.loads(path.read_text(encoding="utf-8"))
    before = len(data["mods"])
    removed, unified = compact(data)
    print(f"{before} -> {len(data['mods'])} entries ({removed} repeated/older removed, {unified} names unified)")
    if "--dry-run" not in sys.argv:
        path.write_text(json.dumps(data, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
