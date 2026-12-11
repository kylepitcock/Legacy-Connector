#!/usr/bin/env python3
"""Tests of the report pipeline: name resolution, the label and closed rules of build_reports.py, compaction of mods.json.
usage: python3 -I -m unittest tools/compat/test_report_names.py   (no network)"""
import pathlib, sys, unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import build_reports as br, compact_mods as cm, report_names as rn

KNOWN = {
    "1.7.10": ["Thaumcraft", "IndustrialCraft 2", "Aether", "Morph", "Morphing Tools", "Ender IO", "Starminer Mod", "Erebus"],
    "1.12.2": ["Thaumcraft", "IndustrialCraft 2 Classic", "Galacticraft Core", "Scape and Run Parasites", "Advanced Lightsabers"],
}
known = {mc: {rn.norm(n): n for n in names} for mc, names in KNOWN.items()}
ALIASES = {rn.norm("IC2"): ["IndustrialCraft 2"], rn.norm("IC2 Classic"): ["IndustrialCraft 2 Classic"]}


def res(text, mc="1.7.10", extra=None):
    return rn.resolve([text] + (extra or []), mc, known, ALIASES)[0]


class Names(unittest.TestCase):
    def test_issue_examples(self):
        for t in ["Thaumcraft 4.2.3.5", "Thaumcraft-1.7.10-4.2.3.5", "Thaumcraft 4", "<Thaumcraft> <4.2.3.5> (<1.7.10>)", "Thaumcraft 4 1.7.10-4.2.3.5", "thaumcraft_1.7.10_4.2.3.5.jar"]:
            self.assertEqual(res(t), "Thaumcraft", t)
        self.assertEqual(res("<Advanced Lightsabers>", "1.12.2"), "Advanced Lightsabers")
        self.assertEqual(res("Thaumcraft_1.12.2_6.1.BETA26 legacyconnector-0.5.3", "1.12.2"), "Thaumcraft")

    def test_alias_and_versions_in_name(self):
        self.assertEqual(res("IC2 1.7.10 remaining issues"), "IndustrialCraft 2")
        self.assertEqual(res("IndustrialCraft 2 2.8.221-ex112", "1.7.10"), "IndustrialCraft 2")  # the "2" is part of the name
        self.assertEqual(res("IC2 Classic 1.5.15", "1.12.2"), "IndustrialCraft 2 Classic")

    def test_no_swallowing(self):
        self.assertEqual(res("Morph 0.9.3"), "Morph")
        self.assertEqual(res("Morphing Tools 1.0"), "Morphing Tools")
        self.assertEqual(res("Morph Extra Stuff Unrelated 1.0"), "Morph Extra Stuff Unrelated")  # a short known name does not swallow a longer text
        self.assertEqual(res("Aether II 1.6"), "Aether II")  # not the Aether (a different mod)

    def test_fuzzy(self):
        self.assertEqual(res("Thaumcraft Tweaks Mod 1.0"), "Thaumcraft Tweaks")  # 62 percent is below the 80 percent bar: its own mod
        self.assertEqual(res("The Erebus 0.4.7"), "Erebus")
        self.assertEqual(res("Starminer 1.7.10"), "Starminer Mod")
        self.assertEqual(res("EnderIO"), "Ender IO")
        self.assertEqual(res("Scape and Run: Parasites 1.10.9 (Minecraft 1.12.2)", "1.12.2"), "Scape and Run Parasites")

    def test_form_field_when_title_unknown(self):
        self.assertEqual(rn.resolve(["Surveillance 9", "Galacticraft Core-1.12.2-4.0.6"], "1.12.2", known)[0], "Galacticraft Core")

    def test_mc(self):
        self.assertEqual(rn.mc_in("1.8 - 1.12.2"), "1.12.2")
        self.assertEqual(rn.mc_in("1.20.1 (Forge)"), "1.20.1")
        self.assertEqual(rn.mc_in("1.4.7 (planned)"), "1.4.7")
        self.assertEqual(rn.mc_in("Beta 1.7.3 (alpha, ModLoader)"), "b1.7.3")
        self.assertEqual(rn.mc_in("Other (1.8 - 1.11.2 are not supported)"), "")

    def test_versions_match_site(self):
        js = (pathlib.Path(__file__).resolve().parents[2] / "docs" / "assets" / "site.js").read_text(encoding="utf-8")
        import re
        lists = [re.findall(r'"([^"]+)"', re.search(r"var %s = \[([^\]]*)\]" % n, js).group(1)) for n in ("SUPPORTED", "PLANNED")]
        self.assertEqual(sorted(lists[0] + lists[1]), sorted(rn.MC_VERSIONS))


def issue(n, state="open", reason=None, labels=(), title="[Compat] Thaumcraft 4.2.3.5 (1.7.10)", result="Fails to load (game starts, mod is disabled)", mc="1.7.10"):
    body = f"### Mod\n\nThaumcraft 4.2.3.5\n\n### Legacy Minecraft version of the mod\n\n{mc}\n\n### Result\n\n{result}\n\n### What works and what doesn't\n\nnothing\n\n### Legacy Connector version / commit\n\n0.5.0"
    return {"number": n, "state": state, "state_reason": reason, "labels": [{"name": l} for l in labels], "title": title, "body": body,
            "created_at": "2026-11-01T10:00:00Z", "closed_at": "2026-12-01T10:00:00Z" if state == "closed" else None}


def rep(i):
    return br.build_report(i, known, ALIASES)


class Rules(unittest.TestCase):
    def test_form_status_for_open_issue(self):
        r = rep(issue(1))
        self.assertEqual((r["status"], r["basis"], r["mod"], r["mc"], r["lc"]), ("fails", "form", "Thaumcraft", "1.7.10", "0.5.0"))

    def test_label_beats_form(self):
        r = rep(issue(2, labels=["compatibility", "status: partial"]))
        self.assertEqual((r["status"], r["basis"], r["lc"]), ("partial", "label", ""))
        self.assertEqual(rep(issue(2, state="closed", reason="completed", labels=["status: loads"]))["status"], "loads")

    def test_closed_as_fixed_is_works(self):
        r = rep(issue(3, state="closed", reason="completed"))
        self.assertEqual((r["status"], r["note"], r["date"]), ("works", "closed as fixed", "2026-12-01"))

    def test_duplicate_and_not_planned_left_out(self):
        self.assertIsNone(rep(issue(4, state="closed", reason="duplicate")))
        self.assertIsNone(rep(issue(5, state="closed", reason="not_planned", labels=["status: works"])))

    def test_awaiting_retest(self):
        self.assertTrue(rep(issue(6, labels=["awaiting retest"]))["awaiting_retest"])
        self.assertNotIn("awaiting_retest", rep(issue(7)))

    def test_title_only_issue_and_placeholder(self):
        i = issue(8, state="closed", reason="completed", title="[Compat] <Advanced Lightsabers> <1.2.2> (<1.12.2>)")
        i["body"] = ""
        r = rep(i)
        self.assertEqual((r["mod"], r["mc"], r["status"]), ("Advanced Lightsabers", "1.12.2", "works"))
        self.assertIsNone(rep({**i, "title": "[Compat] <mod name> <mod version> (<legacy Minecraft version>)", "number": 9}))
        self.assertIsNone(rep({**i, "title": "1.12.2: FutureMC fails at construction", "number": 10}))  # a maintainer's bug issue

    def test_untrusted_text_capped(self):
        i = issue(11)
        i["body"] = i["body"].replace("nothing", "x" * 5000)
        self.assertLessEqual(len(rep(i)["details"]), 400)


class Compaction(unittest.TestCase):
    def test_newest_per_key_and_spelling(self):
        e = lambda n, d, st, v="1", src="corpus", mc="1.7.10": {"name": n, "date": d, "status": st, "version": v, "source": src, "mc": mc, "notes": ""}
        data = {"mods": [e("Ender IO", "2026-10-01", "fails"), e("EnderIO", "2026-11-01", "works"), e("Ender IO", "2026-10-01", "fails"),
                         e("Ender IO", "2026-11-01", "loads", v="2"), e("Ender IO", "2026-10-01", "fails", mc="1.12.2"), e("Ender IO", "2026-10-02", "works", src="client")]}
        removed, unified = cm.compact(data)
        self.assertEqual(removed, 2)
        self.assertEqual({x["name"] for x in data["mods"]}, {"Ender IO"})
        got = {(x["mc"], x["source"], x["version"]): x["status"] for x in data["mods"]}
        self.assertEqual(got[("1.7.10", "corpus", "1")], "works")
        self.assertEqual(len(data["mods"]), 4)

    def test_committed_data_is_compact(self):
        data = cm.json.loads(cm.DATA.read_text(encoding="utf-8"))
        keys = [cm.key(x) for x in data["mods"]]
        self.assertEqual(len(keys), len(set(keys)), "docs/data/mods.json has repeated entries: python3 tools/compat/compact_mods.py")
        spell = {}
        for x in data["mods"]:
            spell.setdefault(cm.norm(x["name"]), set()).add(x["name"])
        self.assertEqual({k: v for k, v in spell.items() if len(v) > 1}, {})


if __name__ == "__main__":
    unittest.main()
