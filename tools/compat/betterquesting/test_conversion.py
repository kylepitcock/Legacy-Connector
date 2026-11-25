import json
import tempfile
import unittest
from pathlib import Path

from convert import Book, StackNames, object_id, slot_id, tsv
from import_progress import import_progress, snbt

PLAYER = "00000000-0000-4000-8000-000000000001"
TEAM = "00000000-0000-4000-8000-000000000010"


class ExampleNames:
    def lookup(self, stack, **options):
        if stack["id:8"] == "known:ore":
            return {"id": "known:ore", "count": 1}, ""
        return None, "item missing"


def example():
    q = {"questID:3": 17, "properties:10": {"betterquesting:10": {"name:8": "quest.title", "tasklogic:8": "OR"}},
         "preRequisites:11": [], "tasks:9": {
             "0:10": {"index:3": 1, "taskID:8": "bq_standard:retrieval",
                      "requiredItems:9": {"0:10": {"id:8": "known:ore", "Count:3": 5}}},
             "1:10": {"index:3": 3, "taskID:8": "bq_standard:checkbox"}},
         "rewards:9": {"0:10": {"index:3": 4, "rewardID:8": "bq_standard:choice",
                      "choices:9": {"0:10": {"id:8": "known:ore"}, "1:10": {"id:8": "missing:gem"}}}}}
    c = {"lineID:3": 3, "order:3": 0, "properties:10": {"betterquesting:10": {"name:8": "Chapter"}},
         "quests:9": {"0:10": {"id:3": 17, "x:3": 1, "y:3": 0}}}
    return {"questDatabase:9": {"0:10": q}, "questLines:9": {"0:10": c}}


class Conversion(unittest.TestCase):
    def test_generated_custom_task_event_listeners_return_architectury_results(self):
        book = Book(example(), {}, ExampleNames(), {})
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            book.write(root)
            script = (root / "minecraft/kubejs/startup_scripts/legacyconnector_bq_task_groups.js").read_text()

        self.assertIn("Java.loadClass('dev.architectury.event.EventResult')", script)
        self.assertEqual(script.count("return EventResult.pass()"), 6)

    def test_stable_source_slots_and_nonclaimable_incomplete_choice(self):
        book = Book(example(), {"quest.title": "The Ore"}, ExampleNames(), {})
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            book.write(root)
            q = json.loads((root / "minecraft/config/ftbquests/quests/chapters/betterquesting_3.snbt").read_text())["quests"][0]
            self.assertEqual(q["tasks"][0]["count"], 5)
            self.assertFalse(q["tasks"][0]["consume_items"])
            self.assertTrue(all(t["optional_task"] for t in q["tasks"][:2]))
            self.assertNotIn("table_data", q["rewards"][0])
            self.assertEqual(q["rewards"][0]["type"], "all_table")
            self.assertEqual(q["rewards"][0]["id"], slot_id(5, 17, 4))
            self.assertEqual(book.groups[q["tasks"][2]["id"]], [[q["tasks"][0]["id"]], [q["tasks"][1]["id"]]])
            self.assertEqual(len(tsv(root / "unresolved.tsv")), 1)

    def test_ignore_nbt_obeys_verified_subtype_families_and_preserves_icon_scope(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "map").write_text("legacy_id\tmetadata\tstatus\tmodern_id\nlegacy:device\t0\tresolved\tnative:device\n")
            (root / "items").write_text("native_id\nnative:device\nnative:a\nnative:b\nnative:icon\n")
            header = "legacy_id\tmetadata\tlegacy_tag\tmodern_id\tcomponents\n"
            (root / "selectors").write_text(header + 'legacy:many\t0\t{"type:8":"a"}\tnative:a\t{}\n' +
                                          'legacy:many\t0\t{"type:8":"b"}\tnative:b\t{}\n')
            (root / "icons").write_text(header + "legacy:missing\t0\t{}\tnative:icon\t{}\n")
            names = StackNames(root / "map", None, root / "selectors", root / "items", root / "icons")
            named = {"id:8": "legacy:device", "tag:10": {"owner:8": "someone"}}
            self.assertIsNone(names.lookup(named)[0])
            self.assertEqual(names.lookup(named, ignore_nbt=True)[0]["id"], "native:device")
            self.assertIsNone(names.lookup({"id:8": "legacy:many", "tag:10": {"type:8": "a"}}, ignore_nbt=True)[0])
            self.assertIsNone(names.lookup({"id:8": "legacy:missing"})[0])
            self.assertEqual(names.lookup({"id:8": "legacy:missing"}, icon=True)[0]["id"], "native:icon")

    def test_shared_team_and_individual_claim_retention(self):
        book = Book(example(), {}, ExampleNames(), {})
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            book.write(root)
            objects = tsv(root / "objects.tsv")
        source = {"questProgress:9": {"0:10": {"questID:3": 17,
            "completed:9": {"0:10": {"uuid:8": PLAYER, "claimed:1": 1, "timestamp:4": 1710000000123}},
            "tasks:9": {
              "0:10": {"taskID:8": "bq_standard:retrieval", "index:3": 1,
                       "userProgress:9": {"0:10": {"uuid:8": PLAYER, "data:9": {"0:3": 2}}}},
              "1:10": {"taskID:8": "bq_standard:checkbox", "index:3": 3, "completeUsers:9": {"0:8": PLAYER}}}}}}
        teams, pending = import_progress(source, example(), objects, book.groups,
                                    [{"legacy_uuid": PLAYER, "ftb_team_uuid": TEAM, "player_uuid": PLAYER}])
        self.assertEqual(pending, [])
        state = next(iter(teams.values()))
        self.assertEqual(state["task_progress"][slot_id(4, 17, 1)], 2)
        self.assertNotIn(slot_id(4, 17, 1), state["completed"])
        self.assertIn(slot_id(8, 17), state["completed"])
        self.assertEqual(state["completed"][object_id(2, 17)], 1710000000123)
        self.assertIn(PLAYER.replace("-", "") + ":" + slot_id(5, 17, 4), state["claimed_rewards"])
        self.assertIn("1710000000123L", snbt(state))
        _, pending = import_progress(source, example(), objects, book.groups, [])
        self.assertTrue(any("unknown destination FTB team" in row for row in pending))


if __name__ == "__main__":
    unittest.main()
