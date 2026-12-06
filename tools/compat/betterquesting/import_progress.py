"""Stage FTB TeamData for an imported BQ QuestProgress.json in an empty output directory."""
import argparse
import json
from collections import defaultdict
from pathlib import Path
from uuid import UUID

from convert import entries, json_key, report, tsv


class Long(int):
    """SNBT long suffix prevents epoch timestamps from being parsed as strings."""


def snbt(value):
    if isinstance(value, dict):
        return "{\n" + ",\n".join(f"{json.dumps(k)}:{snbt(v)}" for k, v in sorted(value.items())) + "\n}"
    if isinstance(value, Long):
        return f"{int(value)}L"
    return json.dumps(value, ensure_ascii=False)


def initialize(team):
    return {"uuid": team.hex, "version": 1, "name": str(team), "task_progress": {}, "completed": {},
            "started": {}, "completion_count": {}, "claimed_rewards": {}}


def tagged_list(node, field):
    values = node.get(field, {})
    if isinstance(values, list):
        return values
    return [v for _, v in entries(values)]


def import_progress(progress, book, object_rows, groups, team_rows):
    route = {}
    for row in team_rows:
        uid, team = UUID(row["legacy_uuid"]), UUID(row["ftb_team_uuid"])
        player = UUID(row["player_uuid"]) if row["player_uuid"] else None
        if uid in route and route[uid] != (team, player):
            raise ValueError(f"Conflicting team/claim identity for {uid}")
        route[uid] = (team, player)
    source_quests = {q["questID:3"]: q for q in book["questDatabase:9"].values()}
    objects = defaultdict(dict)
    task_types = {}
    for row in object_rows:
        task_types[row["ftb_id"]] = row["ftb_type"]
        objects[int(row["legacy_quest_id"])][row["role"], int(row["slot"]), int(row["sub_index"])] = row["ftb_id"]
    team_data, pending = {}, []
    def participant(uid, qid, field):
        record = route.get(UUID(uid))
        if record is None:
            pending.append((qid, field, uid, "unknown destination FTB team"))
            return None, None
        team, player = record
        return team_data.setdefault(team, initialize(team)), player
    def start(data, code, when):
        data["started"][code] = Long(min(when, data["started"].get(code, when)))
    def complete(data, code, when):
        start(data, code, when)
        data["completed"][code] = Long(min(when, data["completed"].get(code, when)))
    def advance(data, code, count, maximum, when):
        if count <= 0:
            return
        start(data, code, when)
        data["task_progress"][code] = Long(max(data["task_progress"].get(code, 0), min(count, maximum)))
        if count >= maximum:
            complete(data, code, when)
    for source in tagged_list(progress, "questProgress:9"):
        qid = source["questID:3"]
        q = source_quests.get(qid)
        if q is None or qid not in objects:
            pending.append((qid, "quest", "", "quest absent from chosen graph"))
            continue
        by_role = objects[qid]
        qcode = by_role["quest", 0, 0]
        for record in tagged_list(source, "completed:9"):
            uid = record["uuid:8"]
            data, player = participant(uid, qid, "quest completion")
            if data is None:
                continue
            # BQ also serializes forced completions and tasks without dates. Epoch+1 is an unknown-time sentinel.
            when = max(1, int(record.get("timestamp:4", 0)))
            complete(data, qcode, when)
            data["completion_count"][qcode] = 1
            auto = by_role.get(("dependency_task", 0, 0))
            if auto:
                advance(data, auto, 1, 1, when)
            if record.get("claimed:1"):
                if player is None:
                    pending.append((qid, "claim", uid, "source claim lacks a reviewed individual player UUID"))
                else:
                    for (role, slot, index), code in by_role.items():
                        if role == "reward":
                            key = player.hex + ":" + code
                            data["claimed_rewards"][key] = Long(min(when, data["claimed_rewards"].get(key, when)))
        source_tasks = {part.get("index:3", i): part for i, part in entries(q["tasks:9"])}
        for position, old in entries(source.get("tasks:9", {})):
            slot = old.get("index:3", position)
            part = source_tasks.get(slot)
            if part is None or old["taskID:8"] != part["taskID:8"]:
                pending.append((qid, "task", str(slot), "task slot or original type differs from book"))
                continue
            required = tagged_list(part, "requiredItems:9")
            maxima = [r.get("Count:3", 1) for r in required] or [1]
            native = [by_role["task", slot, i] for i in range(len(maxima))]
            for uid in tagged_list(old, "completeUsers:9"):
                data, _ = participant(uid, qid, f"task/{slot}")
                if data is not None:
                    for code, maximum in zip(native, maxima):
                        advance(data, code, maximum, maximum, 1)
            for observation in tagged_list(old, "userProgress:9"):
                uid = observation["uuid:8"]
                data, _ = participant(uid, qid, f"task/{slot}")
                counts = tagged_list(observation, "data:9")
                if len(counts) != len(maxima):
                    pending.append((qid, "task counts", json_key(observation), "retrieval slot count differs from book"))
                    continue
                if data is not None:
                    for code, count, maximum in zip(native, counts, maxima):
                        if task_types[code] == "custom" and 0 < count < maximum:
                            pending.append((qid, "task counts", json_key(observation), "predicate awaiting native item"))
                        else:
                            advance(data, code, count, maximum, 1)
    for data in team_data.values():
        for code, branches in groups.items():
            if any(all(member in data["completed"] for member in branch) for branch in branches):
                advance(data, code, 1, 1, 1)
    return team_data, pending


def main():
    p = argparse.ArgumentParser(description=__doc__)
    for name in ("progress", "book", "graph", "teams", "output"):
        p.add_argument(name, type=Path)
    a = p.parse_args()
    if a.output.exists() and any(a.output.iterdir()):
        p.error("choose an empty staging folder so existing FTB progress cannot be overwritten")
    book = json.loads(a.book.read_text(encoding="utf-8"))
    progress = json.loads(a.progress.read_text(encoding="utf-8"))
    if "questProgress:9" not in progress:
        p.error("expected Better Questing's questProgress:9 root")
    objects = tsv(a.graph / "objects.tsv")
    groups = json.loads((a.graph / "minecraft/config/legacyconnector/bq-task-groups.json").read_text())
    teams, pending = import_progress(progress, book, objects, groups, tsv(a.teams))
    a.output.mkdir(parents=True, exist_ok=True)
    dest = a.output / ("pending-review" if pending else "ftbquests")
    dest.mkdir()
    for team, state in teams.items():
        (dest / (str(team) + ".snbt")).write_text(snbt(state) + "\n", encoding="utf-8")
    report(a.output / "pending.tsv", ("quest_id", "field", "value", "reason"), pending)


if __name__ == "__main__":
    main()
