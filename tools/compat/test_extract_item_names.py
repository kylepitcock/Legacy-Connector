import tempfile
import unittest
import zipfile
from pathlib import Path

from extract_item_names import LEGACY_FIELDS, NATIVE_FIELDS, legacy_rows, native_rows, provider_pairs, runtime_legacy_rows, write_table


class LegacyNamesTest(unittest.TestCase):
    def test_ae2_subtype_and_display_evidence(self):
        with tempfile.TemporaryDirectory() as directory:
            raw = Path(directory, "items.csv")
            raw.write_text("Mod:Item:MetaData, Localized Name\n"
                           "example:material:0, Clear, Blue Crystal\n"
                           "example:material:8, item.example.shard.name\n"
                           "example:custom:0, With Charge\n"
                           "example:custom:0, Without Charge\n"
                           "example:untranslated, tile.lost.name\n"
                           "other:outside, An Item\n", encoding="utf-8")
            keys = {"item.example.shard.name": {"Red Shard": {"example.jar!assets/example/lang/en_us.lang"}}}
            rows, conflicts = legacy_rows(raw, {"example"}, keys)
        indexed = {(r[0], r[1]): r for r in rows}
        first = indexed["example:material", 0]
        self.assertEqual(first[3], "Clear, Blue Crystal")
        self.assertEqual(first[-1], "variant")
        self.assertEqual(indexed["example:material", 8][2:4], ("item.example.shard.name", "Red Shard"))
        self.assertEqual(indexed["example:untranslated", 0][3], "")
        self.assertEqual(indexed["example:custom", 0][-1], "nbt")
        self.assertEqual(len(conflicts), 2)
        self.assertNotIn(("other:outside", 0), indexed)

    def test_real_stacks_preserve_damage_and_do_not_flatten_nbt(self):
        def observation(item, meta, text, kind):
            return item, meta, "", text, "en_us", "forge", "example", kind

        with tempfile.TemporaryDirectory() as directory:
            raw = Path(directory, "runtime.tsv")
            write_table(raw, LEGACY_FIELDS, [
                observation("example:tool", 0, "Drill", "damageable"),
                observation("example:cell", 0, "Cell", "plain"),
                observation("example:cell", 0, "Charged Cell", "nbt"),
                observation("example:nbt_only", 3, "Crafting Card", "nbt"),
                observation("example:material", 4, "Copper Dust", "variant"),
            ])
            rows, conflicts = runtime_legacy_rows(raw, {"example"})
        by_id = {row[0]: row for row in rows}
        self.assertEqual(by_id["example:cell"][-1], "nbt")
        self.assertEqual(by_id["example:nbt_only"][3], "")
        self.assertEqual(by_id["example:tool"][-1], "damageable")
        self.assertEqual(by_id["example:material"][-1], "variant")
        self.assertEqual(len(conflicts), 3)

    def test_split_provider_needs_review_and_all_registered_names_remain_observable(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            with zipfile.ZipFile(root / "multi.jar", "w") as jar:
                jar.writestr("META-INF/neoforge.mods.toml", '[[mods]]\nmodId="first"\n[[mods]]\nmodId="second"')
            pairs, review = provider_pairs([
                {"Disposition": "native", "Legacy ids": "first, old", "Native artifact": "multi.jar"}
            ], root)
            self.assertIn(("first", "first"), pairs)
            self.assertEqual(review, [("old", "multi.jar", "first, second")])
            raw = root / "native.tsv"
            row = ("second:shard", "", "", "en_us", "registry", "second")
            write_table(raw, NATIVE_FIELDS, [row])
            self.assertEqual(native_rows(raw), [row])
            write_table(raw, NATIVE_FIELDS, [row, row])
            with self.assertRaisesRegex(ValueError, "Duplicate native registry identity"):
                native_rows(raw)


if __name__ == "__main__":
    unittest.main()
