import json
import tempfile
import unittest
from pathlib import Path

from convert import Book, slot_id, tsv
import convert_1710

IDS = {1: "minecraft:stone", 264: "minecraft:diamond"}


class Names:
    """Resolves only the names the numeric ID table produced."""

    def lookup(self, stack, **options):
        if stack["id:8"] in IDS.values():
            return {"id": stack["id:8"], "count": 1}, ""
        return None, "item missing"


def book_1710():
    """A synthetic 1.7.10 book: numeric short ids, byte counts, one id missing from the table."""
    quest = {"questID:3": 5, "properties:10": {"betterquesting:10": {"name:8": "quest.five", "icon:10": {"id:2": 264, "Count:1": 1, "Damage:2": 0}}},
             "preRequisites:11": [],
             "tasks:9": {"0:10": {"index:3": 0, "taskID:8": "bq_standard:retrieval",
                                  "requiredItems:9": {"0:10": {"id:2": 1, "Count:1": 8, "Damage:2": 0},
                                                      "1:10": {"id:2": 4000, "Count:1": 1, "Damage:2": 2}}}},
             "rewards:9": {"0:10": {"index:3": 0, "rewardID:8": "bq_standard:item",
                                    "rewards:9": {"0:10": {"id:2": 264, "Count:1": 3, "Damage:2": 0}}}}}
    line = {"lineID:3": 1, "order:3": 0, "properties:10": {"betterquesting:10": {"name:8": "Line"}},
            "quests:9": {"0:10": {"id:3": 5, "x:3": 0, "y:3": 0}}}
    return {"format:8": "2.0.0", "questDatabase:9": {"0:10": quest}, "questLines:9": {"0:10": line}}


class Conversion1710(unittest.TestCase):
    def test_numeric_ids_and_byte_counts_become_names_and_ints(self):
        data, missing = convert_1710.convert_book(book_1710(), IDS)
        quest = data["questDatabase:9"]["0:10"]
        first = quest["tasks:9"]["0:10"]["requiredItems:9"]["0:10"]
        self.assertEqual(first, {"id:8": "minecraft:stone", "Count:3": 8, "Damage:2": 0})
        self.assertEqual(quest["rewards:9"]["0:10"]["rewards:9"]["0:10"]["id:8"], "minecraft:diamond")
        self.assertEqual(quest["properties:10"]["betterquesting:10"]["icon:10"]["id:8"], "minecraft:diamond")
        self.assertEqual(missing, {4000})
        self.assertEqual(quest["tasks:9"]["0:10"]["requiredItems:9"]["1:10"]["id:8"], "legacy_id:4000")

    def test_named_stacks_of_a_newer_book_pass_through(self):
        data = {"format:8": "2.0.0", "x:10": {"id:8": "minecraft:stone", "Count:3": 2, "Damage:2": 0}}
        out, missing = convert_1710.convert_book(data, {})
        self.assertEqual(out["x:10"], {"id:8": "minecraft:stone", "Count:3": 2, "Damage:2": 0})
        self.assertEqual(missing, set())

    def test_unknown_format_is_rejected(self):
        with self.assertRaises(ValueError):
            convert_1710.convert_book({"format:8": "9.9.9"}, IDS)

    def test_ids_table_is_read_from_tsv(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "ids.tsv"
            path.write_text("numeric_id\tname\n1\tminecraft:stone\n264\tminecraft:diamond\n")
            self.assertEqual(convert_1710.load_ids(path), IDS)
            self.assertEqual(convert_1710.load_ids(None), {})

    def test_shared_converter_writes_the_book_and_reports_the_unnamed_item(self):
        data, _ = convert_1710.convert_book(book_1710(), IDS)
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            Book(data, {"quest.five": "Five"}, Names(), {}).write(root)
            chapter = json.loads((root / "minecraft/config/ftbquests/quests/chapters/betterquesting_1.snbt").read_text())
            quest = chapter["quests"][0]
            tasks = quest["tasks"]
            self.assertEqual(tasks[0]["item"]["id"], "minecraft:stone")
            self.assertEqual(tasks[0]["count"], 8)
            self.assertEqual(tasks[1]["type"], "custom")  # the unnamed id stays a placeholder task
            self.assertEqual(quest["rewards"][0]["id"], slot_id(5, 5, 0))
            self.assertEqual(quest["rewards"][0]["item"]["id"], "minecraft:diamond")
            self.assertEqual(quest["icon"]["id"], "minecraft:diamond")
            reasons = [row["reason"] for row in tsv(root / "unresolved.tsv")]
            self.assertEqual(reasons, ["item missing"])


if __name__ == "__main__":
    unittest.main()
