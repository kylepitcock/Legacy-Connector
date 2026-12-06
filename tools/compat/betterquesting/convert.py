"""Convert a Better Questing 2.0.0 book to FTB Quests 2101; retain unresolved stack data in a ledger."""
import argparse
import csv
import json
from pathlib import Path


def object_id(kind, number):
    # FTB uses one positive 64-bit ID namespace for every object in the book.
    if not 0 <= number < 2**32:
        raise ValueError(f"Unsupported legacy ID {number}")
    return f"{(kind << 48) | number:016X}"


def write_snbt(path, obj):
    # This subset uses compounds, homogeneous lists, numbers and quoted strings.
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def props(entry):
    return entry["properties:10"]["betterquesting:10"]


def load_item_map(path):
    if path is None:
        return {}
    with path.open(encoding="utf-8", newline="") as data:
        rows = csv.DictReader(data, delimiter="\t")
        result = {}
        for row in rows:
            # A wildcard is a recipe predicate and cannot identify one output item.
            if row["metadata"] == "*":
                continue
            key = (row["legacy_id"], int(row["metadata"]))
            if key in result:
                raise ValueError(f"Duplicate item-map entry {key}")
            result[key] = row
        return result


def entries(value):
    return sorted(((int(k.split(":")[0]), v) for k, v in value.items()), key=lambda pair: pair[0])


def position(placement):
    # BQ's GuiRectangle starts at the top left. FTB positions square buttons by their centers.
    width, height = placement.get("sizeX:3", 24), placement.get("sizeY:3", 24)
    return {"x": (placement["x:3"] + width / 2) / 24, "y": (placement["y:3"] + height / 2) / 24,
            "size": width / 24}


def slot_id(kind, qid, slot=0, sub=0):
    if not (0 <= qid < 2**24 and 0 <= slot < 256 and 0 <= sub < 256):
        raise ValueError(f"Unrepresentable quest object {qid}/{slot}/{sub}")
    # Keep the IDs used by the initial independent-checkmark import.
    if kind == 3 and slot == 0 and sub == 0:
        return object_id(3, qid)
    return f"{(kind << 48) | (qid << 16) | (slot << 8) | sub:016X}"


def tsv(path):
    if path is None:
        return []
    with path.open(newline="", encoding="utf-8") as file:
        return list(csv.DictReader(file, delimiter="\t"))


def report(path, fields, rows):
    with path.open("w", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, delimiter="\t", lineterminator="\n")
        writer.writerow(fields)
        writer.writerows(rows)


def json_key(data):
    return json.dumps(data, ensure_ascii=False, separators=(",", ":"), sort_keys=True)


class StackNames:
    def __init__(self, item_map, retained, selectors, registry, icons=None):
        self.base = load_item_map(item_map)
        self.registry = {r["native_id"] for r in tsv(registry)}
        self.retained = {(r["legacy_id"], int(r["metadata"])): r["modern_id"] for r in tsv(retained)}
        self.selectors = {(r["legacy_id"], int(r["metadata"]), json_key(json.loads(r["legacy_tag"]))):
                          (r["modern_id"], json.loads(r["components"])) for r in tsv(selectors)}

        self.icons = {(r["legacy_id"], int(r["metadata"]), json_key(json.loads(r["legacy_tag"]))):
                      (r["modern_id"], json.loads(r["components"])) for r in tsv(icons)}
        self.tag_families = {}
        for (item, meta, tag), (name, _) in self.selectors.items():
            self.tag_families.setdefault((item, meta), set()).add(name)

    def lookup(self, raw, icon=False, ignore_nbt=False):
        key = (raw["id:8"], raw.get("Damage:2", 0))
        tag = raw.get("tag:10", {})
        other = set(raw) - {"id:8", "Damage:2", "Count:3", "tag:10", "OreDict:8"}
        if other:
            return None, "unrecognized fields " + ", ".join(sorted(other))
        if ignore_nbt:
            family = self.tag_families.get(key, set())
            if len(family) > 1:
                return None, "ignored NBT spans multiple native item IDs"
            tag = {}
        selector_key = (*key, json_key(tag))
        selector = (self.icons.get(selector_key) if icon else None) or self.selectors.get(selector_key)
        components = {}
        if selector is not None:
            native_id, components = selector
        elif tag:
            return None, "legacy NBT needs a component selector"
        else:
            row = self.base.get(key, {})
            native_id = row.get("modern_id") if row.get("status") == "resolved" else self.retained.get(key)
        if not native_id or native_id not in self.registry:
            return None, "missing registered item or matching metadata"
        item = {"id": native_id, "count": 1}
        if components:
            item["components"] = components
        return item, ""


class Book:
    def __init__(self, data, strings, names, dimensions, ore_tags=None):
        self.data = data
        self.names = names
        self.strings = strings
        self.dimensions = dimensions
        self.ore_tags = ore_tags or {}
        self.ore_tasks = {}
        self.dependency_tasks = []
        self.translations = {}
        self.gaps = []
        self.object_rows = []
        self.groups = {}
        self.source_quests = {q["questID:3"]: q for q in data["questDatabase:9"].values()}
        if len(self.source_quests) != len(data["questDatabase:9"]):
            raise ValueError("Duplicate quest IDs")

    def localized(self, key):
        return self.strings.get(key, key)

    def label(self, kind, code, name):
        self.translations[f"{kind}.{code}.title"] = name

    def stack(self, raw, qid, role, allow_ore=False, ignore_nbt=False):
        item, why = self.names.lookup(raw, icon=(role == "icon"), ignore_nbt=ignore_nbt)
        ore = raw.get("OreDict:8")
        if ore and not allow_ore:
            item, why = None, "ore dictionary predicate " + ore
        if item is None:
            self.gaps.append((qid, role, why, json_key(raw)))
        return item

    def make_tasks(self, qid, quest):
        original = props(quest)
        alternatives = original.get("tasklogic:8") == "OR"
        tasks = []
        groups = []
        for position, part in entries(quest["tasks:9"]):
            slot = part.get("index:3", position)
            source_type = part["taskID:8"].split(":")[-1]
            members = []
            if source_type == "checkbox":
                members.append({"type": "checkmark"})
            elif source_type == "location":
                dimension = self.dimensions.get(part["dimension:3"])
                if part["range:3"] == -1 and dimension:
                    members.append({"type": "dimension", "dimension": dimension})
                else:
                    members.append({"type": "custom"})
                    self.gaps.append((qid, f"task/{slot}", "unavailable dimension", json_key(part)))
            elif source_type == "retrieval":
                for index, raw in entries(part["requiredItems:9"]):
                    ore = raw.get("OreDict:8")
                    ore_tag = self.ore_tags.get(ore) if ore else None
                    ignore = bool(part.get("ignoreNBT:1"))
                    if ore_tag and (ignore or not raw.get("tag:10")):
                        # BQ compares the exemplar OR the ore ingredient. Its empty NBT check also
                        # rejects a non-empty tag under partial matching unless ignoreNBT is set.
                        exemplar, _ = self.names.lookup(raw, ignore_nbt=ignore)
                        if exemplar and exemplar.get("components"):
                            self.gaps.append((qid, f"task/{slot}/{index}", "ore exemplar needs component comparison", json_key(raw)))
                            members.append({"type": "custom"})
                        else:
                            members.append({"type": "custom", "_ore": {"tag": ore_tag, "ore": ore,
                                            "exemplar": exemplar["id"] if exemplar else "",
                                            "count": raw.get("Count:3", 1), "ignore_nbt": ignore}})
                        continue
                    item = self.stack(raw, qid, f"task/{slot}/{index}", ignore_nbt=ignore)
                    if item:
                        match = "none" if part.get("ignoreNBT:1") else "fuzzy" if raw.get("tag:10") and part.get("partialMatch:1") else "strict"
                        if item.get("components") and part.get("ignoreNBT:1"):
                            # The selected component identifies a legacy item subtype.
                            match = "fuzzy"
                        members.append({"type": "item", "item": item, "count": raw.get("Count:3", 1),
                                        "consume_items": False, "match_components": match})
                    else:
                        members.append({"type": "custom"})
            else:
                raise ValueError(f"Unsupported task {part['taskID:8']}")
            if not members:
                raise ValueError(f"Quest {qid} task {slot} is empty")
            codes = []
            for index, task in enumerate(members):
                code = slot_id(3 if slot == 0 and index == 0 else 4, qid, slot, index)
                task["id"] = code
                if alternatives:
                    task["optional_task"] = True
                if task["type"] == "custom":
                    ore = task.pop("_ore", None)
                    if ore:
                        self.ore_tasks[code] = ore
                        name = f"{ore['count']} × {ore['ore']} (#{ore['tag']})"
                        if ore["exemplar"]:
                            task["recipe_focus"] = {"id": ore["exemplar"], "count": 1}
                    elif source_type == "location":
                        name = part["name:8"]
                    else:
                        raw = entries(part["requiredItems:9"])[index][1]
                        name = f"{raw.get('Count:3', 1)} × {raw['id:8']} #{raw.get('Damage:2', 0)}"
                    self.label("task", code, name)
                self.object_rows.append((qid, "task", slot, index, code, task["type"]))
                tasks.append(task)
                codes.append(code)
            groups.append(codes)
        if not tasks and quest["preRequisites:11"]:
            # FTB raw progress for an empty quest can be 100%, but it has no Task.onCompleted
            # transition to record completion and notify quests that depend on it.
            code = slot_id(10, qid)
            self.dependency_tasks.append(code)
            tasks.append({"id": code, "type": "custom"})
            self.object_rows.append((qid, "dependency_task", 0, 0, code, "custom"))
            self.label("task", code, "Complete the prerequisite quests")
        if alternatives and groups:
            code = slot_id(8, qid)
            tasks.append({"type": "custom", "id": code})
            self.groups[code] = groups
            self.label("task", code, "Complete any one of the listed alternatives")
        return tasks

    def make_rewards(self, qid, quest):
        rewards = []
        for position, part in entries(quest["rewards:9"]):
            slot = part.get("index:3", position)
            code = slot_id(5, qid, slot)
            choice = part["rewardID:8"] == "bq_standard:choice"
            if not choice and part["rewardID:8"] != "bq_standard:item":
                raise ValueError(f"Unsupported reward {part['rewardID:8']}")
            key = "choices:9" if choice else "rewards:9"
            source = entries(part[key])
            candidates = []
            for index, raw in source:
                item = self.stack(raw, qid, f"reward/{slot}/{index}", allow_ore=True)
                if item:
                    candidates.append({"id": slot_id(7, qid, slot, index), "type": "item", "item": item,
                                       "count": raw.get("Count:3", 1)})
            if len(candidates) != len(source) or not source:
                # An unbound AllTableReward.claim returns false, so the player's claim stays available.
                reward = {"type": "all_table", "exclude_from_claim_all": True}
                self.label("reward", code, "Original reward awaiting item conversion")
            elif not choice and len(candidates) == 1:
                reward = candidates[0]
            else:
                reward = {"type": "choice" if choice else "all_table",
                          "table_data": {"rewards": candidates, "loot_size": 1}}
            reward.update(id=code, team_reward=False, auto="enabled" if props(quest).get("autoclaim:1") else "disabled")
            rewards.append(reward)
            self.object_rows.append((qid, "reward", slot, 0, code, reward["type"]))
        return rewards

    def native_quest(self, qid, placement):
        quest = self.source_quests[qid]
        settings = props(quest)
        code = object_id(2, qid)
        deps = quest["preRequisites:11"]
        absent = set(deps) - self.source_quests.keys()
        if absent:
            raise ValueError(f"Quest {qid} references missing prerequisites {absent}")
        native = {"id": code, **position(placement),
                  "dependencies": [object_id(2, n) for n in deps],
                  "tasks": self.make_tasks(qid, quest), "rewards": self.make_rewards(qid, quest)}
        if settings.get("questlogic:8") == "OR":
            native["min_required_dependencies"] = 1
        if settings.get("visibility:8") == "ALWAYS":
            native.update(hide_until_deps_visible=False, hide_until_deps_complete=False)
        else:
            native["hide_until_deps_visible"] = True
        if settings.get("issilent:1"):
            native["disable_toast"] = True
        if icon := settings.get("icon:10"):
            if item := self.stack(icon, qid, "icon", allow_ore=True):
                native["icon"] = item
        self.label("quest", code, self.localized(settings["name:8"]))
        self.translations[f"quest.{code}.quest_desc"] = self.localized(settings.get("desc:8", "")).split("%n")
        self.object_rows.append((qid, "quest", 0, 0, code, "quest"))
        return native

    def write(self, out):
        destination = out / "minecraft/config/ftbquests/quests"
        placed = set()
        for _, chapter in entries(self.data["questLines:9"]):
            cid = chapter["lineID:3"]
            name = f"betterquesting_{cid}"
            code = object_id(1, cid)
            native = {"id": code, "filename": name, "order_index": chapter["order:3"], "quests": [], "quest_links": []}
            settings = props(chapter)
            self.label("chapter", code, self.localized(settings["name:8"]))
            if "desc:8" in settings:
                self.translations[f"chapter.{code}.chapter_subtitle"] = self.localized(settings["desc:8"]).split("%n")
            if icon := props(chapter).get("icon:10"):
                if item := self.stack(icon, f"chapter:{cid}", "icon", allow_ore=True):
                    native["icon"] = item
            for index, placement in entries(chapter["quests:9"]):
                qid = placement["id:3"]
                if qid in placed:
                    native["quest_links"].append({"id": slot_id(9, cid, index >> 8, index & 255),
                        "linked_quest": object_id(2, qid), **position(placement)})
                else:
                    native["quests"].append(self.native_quest(qid, placement))
                    placed.add(qid)
            write_snbt(destination / "chapters" / (name + ".snbt"), native)
        missing = sorted(self.source_quests.keys() - placed)
        if missing:
            name = "betterquesting_unplaced"
            code = object_id(1, 2**32-1)
            self.label("chapter", code, "Unlisted quests")
            write_snbt(destination / "chapters" / (name + ".snbt"), {
                "id": code, "filename": name, "always_invisible": True, "order_index": 32767,
                "quests": [self.native_quest(qid, {"x:3": i * 24, "y:3": 0}) for i, qid in enumerate(missing)]})
        write_snbt(destination / "lang/en_us.snbt", self.translations)
        report(out / "unresolved.tsv", ("legacy_quest_id", "role", "reason", "source"), self.gaps)
        report(out / "objects.tsv", ("legacy_quest_id", "role", "slot", "sub_index", "ftb_id", "ftb_type"), self.object_rows)
        write_snbt(out / "minecraft/config/legacyconnector/bq-task-groups.json", self.groups)
        startup = out / "minecraft/kubejs/startup_scripts"
        startup.mkdir(parents=True, exist_ok=True)
        script = Path(__file__).with_name("task_groups.js").read_text(encoding="utf-8")
        (startup / "legacyconnector_bq_task_groups.js").write_text(
            script.replace("/* BQ_GROUPS */ {}", json_key(self.groups)).replace(
                "/* BQ_ORES */ {}", json_key(self.ore_tasks)).replace(
                "/* BQ_DEPENDENCIES */ []", json_key(self.dependency_tasks)), encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("book", "language", "output"):
        parser.add_argument(arg, type=Path)
    parser.add_argument("--ore-tags", type=Path, help="tagFor(ore) TSV from a loaded registry: ore_name, native_tag, member_count")
    parser.add_argument("--icons", type=Path, help="exact visual-only selectors; same fields as --selectors")
    for arg in ("item-map", "retained", "selectors", "registry", "dimensions"):
        parser.add_argument("--" + arg, type=Path, required=True)
    args = parser.parse_args()
    if args.output.exists() and any(args.output.iterdir()):
        parser.error("Use an empty staging directory for the converted book")
    data = json.loads(args.book.read_text(encoding="utf-8"))
    if data["format:8"] != "2.0.0":
        parser.error("Expected Better Questing format 2.0.0")
    language = dict(line.split("=", 1) for line in args.language.read_text(encoding="utf-8-sig").splitlines()
                    if "=" in line and not line.startswith("#"))
    names = StackNames(args.item_map, args.retained, args.selectors, args.registry, args.icons)
    dimensions = {int(r["legacy_id"]): r["modern_id"] for r in tsv(args.dimensions)}
    ores = {r["ore_name"]: r["native_tag"] for r in tsv(args.ore_tags) if int(r["member_count"]) > 0}
    Book(data, language, names, dimensions, ores).write(args.output)


if __name__ == "__main__":
    main()
