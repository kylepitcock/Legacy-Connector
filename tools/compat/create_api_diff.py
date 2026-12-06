#!/usr/bin/env python3
"""Diff of the Create API between its Forge 1.20.1 build and its NeoForge 1.21.1 build (the input of the Create bridge tables).

usage: create_api_diff.py <create-1.20.1.jar> <create-1.21.1.jar> <work dir> [--gradle]

Step 1 merges each Create jar with the jars it bundles (META-INF/jarjar: Ponder, Catnip, Registrate, Flywheel) into <work>/old.jar and
<work>/new.jar (MixinExtras and other non-API jars are left out). Step 2 (--gradle) runs `./gradlew libApiDiff` over the Create, Ponder, Catnip,
Registrate and Flywheel packages with the Minecraft class renames (mc-classes.tsv + lib-classes.tsv) applied to the old descriptors, and writes
<work>/diff.tsv: one line per old public symbol the new jar lacks (`class|method|field|retype|colour TAB symbol`).
Step 3 prints a summary per package and per kind; `gen_create_tables_1201.py` turns diff.tsv into forward/1.20.1/lib-*.tsv rows.
Nothing here is typed from memory: every row comes from the two jars.
"""
import collections, os, pathlib, subprocess, sys, zipfile

KEEP = ("ponder", "registrate", "flywheel", "catnip")
PKGS = "com/simibubi/create/,net/createmod/,com/tterrag/registrate/,dev/engine_room/flywheel/,com/jozufozu/flywheel/"
ROOT = pathlib.Path(__file__).resolve().parents[2]
TABLES = ROOT / "loader/src/main/resources/legacyconnector/forward/1.20.1"


def merge(create, out):
    names = set()
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z, zipfile.ZipFile(create) as src:
        for e in src.infolist():
            if e.filename.endswith(".class") and not e.filename.startswith("META-INF/") and e.filename not in names:
                names.add(e.filename)
                z.writestr(e.filename, src.read(e))
        for e in src.infolist():
            if e.filename.startswith("META-INF/jarjar/") and e.filename.endswith(".jar") and any(k in e.filename.lower() for k in KEEP):
                import io
                with zipfile.ZipFile(io.BytesIO(src.read(e))) as inner:
                    for ie in inner.infolist():
                        if ie.filename.endswith(".class") and not ie.filename.startswith("META-INF/") and ie.filename not in names:
                            names.add(ie.filename)
                            z.writestr(ie.filename, inner.read(ie))
    return len(names)


def main():
    old, new, work = (pathlib.Path(a) for a in sys.argv[1:4])
    work.mkdir(parents=True, exist_ok=True)
    print("old classes", merge(old, work / "old.jar"), "new classes", merge(new, work / "new.jar"))
    if "--gradle" in sys.argv:
        renames = work / "renames.tsv"
        renames.write_text("".join((TABLES / f).read_text(encoding="utf8") for f in ("mc-classes.tsv", "lib-classes.tsv")), encoding="utf8")
        subprocess.run(["./gradlew", "libApiDiff", "-q", f"-Pold={work / 'old.jar'}", f"-Pnew={work / 'new.jar'}", f"-Ppkgs={PKGS}",
                        f"-Preport={work / 'diff.tsv'}", f"-Prenames={renames}"], cwd=ROOT, check=True, stdin=subprocess.DEVNULL)
    d = work / "diff.tsv"
    if d.exists():
        kinds, pk = collections.Counter(), collections.Counter()
        for l in d.read_text(encoding="utf8").splitlines():
            p = l.split("\t")
            kinds[p[0]] += 1
            pk["/".join(p[1].split("/")[:4]) if p[0] == "class" else "/".join(p[1].split(".")[0].split("/")[:4])] += 1
        print(dict(kinds))
        for k, v in pk.most_common(15):
            print(f"{v:6d} {k}")


if __name__ == "__main__":
    main()
