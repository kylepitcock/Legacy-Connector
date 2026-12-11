#!/usr/bin/env python3
"""Proposes status labels for the 'compatibility' issues (read-only: it only reads from GitHub, the maintainer applies the labels).

usage: propose_issue_labels.py [owner/repo] [out.tsv]     default out: build/devtools/issue-status-labels.tsv
Columns: issue, state, proposed label(s) ("," separated), reason. Rules, per issue:
  closed as duplicate / not planned           -> no label (left out of the site)
  closed as completed                         -> status: works  (closed as fixed)
  open, the maintainer's last comment says a fix is out ("fixed", "retest", ...) and the reporter has not answered since
                                              -> the form's status label + awaiting retest
  open, the reporter answered after such a comment: "works now" -> status: works; anything else -> the form's status
  open otherwise                              -> the status the form says
  not a player report (no form, no [Compat] title) -> no label
"""
import json, pathlib, re, subprocess, sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import build_reports as br

repo = sys.argv[1] if len(sys.argv) > 1 else "KyleBeep/Legacy-Connector"
out = pathlib.Path(sys.argv[2]) if len(sys.argv) > 2 else pathlib.Path(__file__).resolve().parents[2] / "build" / "devtools" / "issue-status-labels.tsv"
FIX = re.compile(r"\b(fixed|fix (?:is|landed|in)|should (?:work|load|now)|please (?:re-?test|try)|re-?test|nightly|on master|merged|now (?:works|loads|starts))\b", re.I)
GOOD = re.compile(r"\b(works? now|now works|working now|fixed|confirmed|resolved|thanks?,? (?:it )?works|all good|no (?:more )?(?:crash|problem|issue)s?)\b", re.I)
BAD = re.compile(r"\b(still|not (?:work|fixed)|doesn'?t work|crash(?:es|ed)? (?:again|still))\b", re.I)


def gh(path):
    raw = subprocess.run(["gh", "api", "--paginate", path], check=True, capture_output=True, text=True, encoding="utf-8", errors="replace").stdout
    return json.loads(re.sub(r"\]\s*\[", ",", raw)) if raw.strip() else []


def main():
    issues = [i for i in gh(f"repos/{repo}/issues?labels=compatibility&state=all&per_page=100") if "pull_request" not in i]
    owner = repo.split("/")[0].lower()
    rows = []
    for i in sorted(issues, key=lambda x: x["number"]):
        n, state, reason = i["number"], i["state"], i.get("state_reason")
        sec = br.sections(i.get("body"))
        form = br.form_status(sec)
        player = bool(sec) or (i.get("title") or "").lower().startswith("[compat]")
        if state == "closed" and reason in br.SKIP_REASONS:
            rows.append((n, state, "", f"closed as {reason.replace('_', ' ')}: stays off the site"))
            continue
        if not player:
            rows.append((n, state, "", "not a player report (maintainer issue)"))
            continue
        if state == "closed":
            rows.append((n, state, "status: works", "closed as completed (fixed)"))
            continue
        if not form:
            rows.append((n, state, "", "no result in the form: set the status by hand"))
            continue
        comments = gh(f"repos/{repo}/issues/{n}/comments?per_page=100")
        last_m = next((c for c in reversed(comments) if c["user"]["login"].lower() == owner and FIX.search(c["body"] or "")), None)
        label = "status: " + form
        if not last_m:
            rows.append((n, state, label, "status from the form; no maintainer fix announcement"))
            continue
        after = [c for c in comments if c["created_at"] > last_m["created_at"] and c["user"]["login"].lower() == i["user"]["login"].lower()]
        if not after:
            rows.append((n, state, label + ",awaiting retest", f"maintainer announced a fix on {last_m['created_at'][:10]}; reporter has not answered since"))
        else:
            txt = after[-1]["body"] or ""
            if GOOD.search(txt) and not BAD.search(txt):
                rows.append((n, state, "status: works", f"reporter confirmed on {after[-1]['created_at'][:10]}"))
            else:
                rows.append((n, state, label, f"reporter answered after the fix announcement on {after[-1]['created_at'][:10]} (not a confirmation): check by hand"))
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text("issue\tstate\tlabels\treason\n" + "".join("\t".join(map(str, r)) + "\n" for r in rows), encoding="utf-8")
    print(f"{len(rows)} issue(s) -> {out}")


if __name__ == "__main__":
    main()
