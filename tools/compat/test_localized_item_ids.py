"""Exercise the shared recipe/quest mapping and its on-disk formats."""
import csv
import json
import tempfile
import unittest
from pathlib import Path

import localized_item_ids as ids


def tsv(path, header, data):
    with path.open("w", encoding="utf-8", newline="") as out:
        writer = csv.writer(out, delimiter="\t")
        writer.writerow(header)
        writer.writerows(data)


class LocalizedItemIds(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.folder = Path(tmp.name)
        self.legacy = self.folder / "legacy.tsv"
        self.modern = self.folder / "modern.tsv"
        self.policy = self.folder / "providers.tsv"
        self.output = self.folder / "map.tsv"
        self.overrides = self.folder / "overrides.tsv"
        tsv(self.policy, ("legacy_provider", "modern_provider"), [("previous", "successor")])

    def old(self, *rows):
        tsv(self.legacy, ("legacy_id", "metadata", *ids.NAME_FIELDS, "stack_kind"),
            [row + ("variant",) if len(row) == 7 else row for row in rows])

    def new(self, *rows):
        tsv(self.modern, ("native_id", *ids.NAME_FIELDS), rows)

    def resolve(self, overrides=None, locale="en_us"):
        ids.write_map(self.output, legacy_file=self.legacy, modern_file=self.modern,
                      providers_file=self.policy, overrides_file=overrides, locale=locale)
        with self.output.open(encoding="utf-8") as out:
            return list(csv.DictReader(out, delimiter="\t"))

    def test_stack_metadata_and_providers_bound_the_lookup(self):
        self.old(("old:material", 0, "item.dust", "§bCopper Dust", "en_us", "old.jar!en_us", "previous"),
                 ("old:material", 1, "item.rod", "Copper Rod", "en_us", "old.jar!en_us", "previous"),
                 ("old:material", "*", "", "", "en_us", "quest", "previous"),
                 ("old:material", 32767, "", "", "en_us", "recipe", "previous"))
        self.new(("new:dust", "item.new.dust", "Copper Dust", "en_us", "registry:new:dust", "successor"),
                 ("new:rod", "item.new.rod", "Copper Rod", "en_us", "registry:new:rod", "successor"),
                 ("unrelated:dust", "item.unrelated.dust", "Copper Dust", "en_us", "other.jar", "unrelated"))
        rows = self.resolve()
        self.assertEqual(ids.read_resolved(self.output),
                         {("old:material", 0): "new:dust", ("old:material", 1): "new:rod"})
        for row in rows:
            if row["metadata"] in ("*", "32767"):
                self.assertEqual(row["method"], "wildcard_metadata")
            else:
                self.assertEqual(row["method"], "unique_localization")
                self.assertIn("old.jar!en_us", row["legacy_evidence"])
                self.assertIn("registry:new:", row["modern_evidence"])

    def test_duplicate_display_names_in_either_direction_need_review(self):
        self.old(("old:mat", 0, "first", "Plate", "en_us", "a", "previous"),
                 ("old:mat", 1, "second", "Plate", "en_us", "a", "previous"),
                 ("old:rod", 0, "rod", "Rod", "en_us", "a", "previous"))
        self.new(("new:plate", "first", "Plate", "en_us", "b", "successor"),
                 ("new:rod", "rod", "Rod", "en_us", "b", "successor"),
                 ("new:other_rod", "other.rod", "Rod", "en_us", "b", "successor"))
        a, b, c = self.resolve()
        self.assertEqual(a["method"], "multiple_legacy_items")
        self.assertEqual(b["method"], "multiple_legacy_items")
        self.assertEqual(c["method"], "multiple_native_items")
        self.assertEqual(json.loads(c["candidates"]), ["new:other_rod", "new:rod"])
        self.assertFalse(ids.read_resolved(self.output))

    def test_conflicting_evidence_preserved_and_never_accepted(self):
        self.old(("old:dust", 0, "old.key", "Iron", "en_us", "resource-pack", "previous"),
                 ("old:dust", 0, "old.key", "Copper", "en_us", "old.jar", "previous"),
                 ("old:other", 0, "thing", "Other", "en_us", "old.jar", "previous"))
        self.new(("new:other", "new.key", "Other", "en_us", "mod.jar", "successor"),
                 ("new:other", "new.key", "Different", "en_us", "resource-pack", "successor"))
        a, b = self.resolve()
        self.assertEqual(a["method"], "conflicting_legacy_names")
        self.assertEqual(json.loads(a["display_names"]), ["Copper", "Iron"])
        self.assertEqual(b["method"], "conflicting_native_names")
        self.assertFalse(ids.read_resolved(self.output))

    def test_missing_labels_and_locales_do_not_fall_back_to_guesses(self):
        self.old(("old:mat", 0, "item.a.name", "item.a.name", "en_us", "a", "previous"),
                 ("old:mat", 1, "item.b.name", "%s Plate", "en_us", "a", "previous"),
                 ("old:mat", 2, "item.c.name", "Iron", "en_us", "a", "previous"),
                 ("old:mat", 3, "item.d.name", "Co", "en_us", "a", "previous"))
        self.new(("new:mat", "item.a.name", "item.a.name", "en_us", "b", "successor"),
                 ("new:plate", "item.b.name", "%s Plate", "en_us", "b", "successor"),
                 ("new:iron", "item.c.name", "Iron", "fr_fr", "b", "successor"),
                 ("new:co", "item.d.name", "CO", "en_us", "b", "successor"))
        self.assertEqual([r["method"] for r in self.resolve()],
                         ["no_localized_legacy_name"] * 2 + ["no_matching_native_name"] * 2)

    def test_reviewed_overrides_must_name_a_known_candidate_provider(self):
        self.old(("old:dust", 0, "old.dust", "Dust", "en_us", "a", "previous"))
        self.new(("new:powder", "new.powder", "Powder", "en_us", "b", "successor"),
                 ("other:powder", "other.powder", "Powder", "en_us", "c", "other"))
        header = ("legacy_id", "metadata", "modern_id", "reason")
        tsv(self.overrides, header, [("old:dust", 0, "new:powder", "confirmed in recipe book")])
        row, = self.resolve(self.overrides)
        self.assertEqual(row["method"], "reviewed_override")
        self.assertEqual(row["override_reason"], "confirmed in recipe book")
        self.assertEqual(ids.read_resolved(self.output), {("old:dust", 0): "new:powder"})
        previous_bytes = self.output.read_bytes()
        for target in ("other:powder", "new:absent"):
            tsv(self.overrides, header, [("old:dust", 0, target, "reviewed")])
            with self.assertRaises(ValueError):
                self.resolve(self.overrides)
            self.assertEqual(self.output.read_bytes(), previous_bytes)

    def test_stack_specific_route_cannot_match_another_metadata(self):
        self.old(("old:ingot", 0, "", "Iron Ingot", "en_us", "a", "previous"),
                 ("old:ingot", 1, "", "Copper Ingot", "en_us", "a", "previous"))
        self.new(("vanilla:iron_ingot", "", "Iron Ingot", "en_us", "b", "minecraft"),
                 ("vanilla:copper_ingot", "", "Copper Ingot", "en_us", "b", "minecraft"))
        tsv(self.policy, ("legacy_provider", "modern_provider", "legacy_id", "metadata"),
            [("previous", "minecraft", "old:ingot", 1)])
        iron, copper = self.resolve()
        self.assertEqual(iron["method"], "no_replacement_provider")
        self.assertEqual(copper["modern_id"], "vanilla:copper_ingot")

    def test_selectors_keep_complete_typed_nbt(self):
        header = ("legacy_id", "metadata", "legacy_tag", "modern_id", "components", "reason")
        tag = {"type:8": "fire", "tier:3": 1}
        components = {"new:aspect": {"key": "new:fire"}}
        tsv(self.overrides, header, [("old:shard", 0, json.dumps(tag), "new:crystal",
                                      json.dumps(components), "both stack forms checked")])
        rules = ids.read_stack_selectors(self.overrides)
        self.assertEqual(ids.resolve_tagged_stack(rules, "old:shard", 0, {"tier:3": 1, "type:8": "fire"}),
                         ("new:crystal", components))
        for extra in [dict(tag, owner="player"), {"tier:1": 1, "type:8": "fire"}, {}, None]:
            self.assertIsNone(ids.resolve_tagged_stack(rules, "old:shard", 0, extra))
        for damage in [1, None, "*"]:
            self.assertIsNone(ids.resolve_tagged_stack(rules, "old:shard", damage, tag))

    def test_review_can_withhold_a_known_same_name_with_different_contents(self):
        self.old(("old:compound", 0, "old.name", "Salt", "en_us", "a", "previous"))
        self.new(("new:salt", "new.name", "Salt", "en_us", "b", "successor"))
        tsv(self.overrides, ("legacy_id", "metadata", "modern_id", "reason"),
            [("old:compound", 0, "", "Pack gives this compound a different formula")])
        row, = self.resolve(self.overrides)
        self.assertEqual(row["method"], "reviewed_hold")
        self.assertEqual(json.loads(row["candidates"]), ["new:salt"])
        self.assertFalse(ids.read_resolved(self.output))

    def test_preserve_durability_and_nbt_and_do_not_fill_in_missing_metadata(self):
        self.old(("old:tool", 0, "toolname", "Hammer", "en_us", "items", "previous", "damageable"),
                 ("old:tool", 23, "toolname", "Hammer", "en_us", "items", "previous", "damageable"),
                 ("old:charged", 0, "charge", "Charged", "en_us", "items", "previous", "nbt"),
                 ("old:mat", 1, "silver", "Silver", "en_us", "items", "previous", "unknown"))
        self.new(("new:tool", "tool", "Hammer", "en_us", "items", "successor"),
                 ("new:silver", "silvername", "Silver", "en_us", "items", "successor"),
                 ("new:charged", "charged", "Charged", "en_us", "items", "successor"))
        decisions = {(r["legacy_id"], r["metadata"]): r["method"] for r in self.resolve()}
        self.assertEqual(decisions["old:tool", "23"], "needs_durability_conversion")
        self.assertEqual(decisions["old:charged", "0"], "needs_nbt_conversion")
        self.assertEqual(decisions["old:mat", "1"], "unverified_metadata_variant")
        mapping = ids.read_resolved(self.output)
        self.assertEqual(ids.resolve_stack(mapping, "old:tool", 0, has_nbt=False), "new:tool")
        self.assertIsNone(ids.resolve_stack(mapping, "old:tool", None, has_nbt=False))
        self.assertIsNone(ids.resolve_stack(mapping, "old:tool", 23, has_nbt=False))
        self.assertIsNone(ids.resolve_stack(mapping, "old:tool", 0, has_nbt=True))
        self.assertIsNone(ids.resolve_stack(mapping, "old:tool", "*", has_nbt=False))

    def test_deterministic_across_input_order_and_repeated_observations(self):
        old = ("old:a", 0, "a", "É", "en_us", "old", "previous")
        one = ("new:a", "key", "E\u0301", "en_us", "new.jar", "successor")
        two = ("new:a", "key", "É", "en_us", "item dump", "successor")
        self.old(old)
        self.new(one, two)
        self.resolve()
        before = self.output.read_bytes()
        self.old(old, old)
        self.new(two, one, two)
        self.resolve()
        self.assertEqual(before, self.output.read_bytes())
        self.assertEqual(ids.read_resolved(self.output), {("old:a", 0): "new:a"})


if __name__ == "__main__":
    unittest.main()
