#!/usr/bin/env python3
"""Builds docs/data/reports.json from the GitHub issues labelled 'compatibility' (the compatibility report form).

usage: build_reports.py [owner/repo]     needs the GitHub CLI (gh) logged in, or GH_TOKEN set.
Issue text is untrusted: only whitelisted fields are copied, lengths are capped, and the site renders them as text.

The status of a report is the issue's LABEL, not the status picked in the form (the form is the player's first impression, labels are kept
current after retests): `status: works|partial|loads|fails|crashes`. Order of authority:
  1. a `status: ...` label                    (note: label)
  2. closed as completed, no status label     -> works ("closed as fixed")
  3. the status chosen in the form / the body (open issues only)
Issues closed as duplicate or not planned are left out. The label `awaiting retest` becomes `awaiting_retest: true` (a fix is released, the
reporter has not confirmed it yet). The mod name is resolved to the name listed on the site (report_names.py); the reporter's text is kept as `reported_as`.
"""
import json, re, subprocess, sys, pathlib

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import report_names as rn

STATUS = [("works", "works"), ("partially", "partial"), ("fails", "fails"), ("crashes", "crashes")]
LABELS = {"status: works": "works", "status: partial": "partial", "status: loads": "loads", "status: fails": "fails", "status: crashes": "crashes"}
RETEST = "awaiting retest"
SKIP_REASONS = ("duplicate", "not_planned")


def sections(body):
    out, key = {}, None
    for line in (body or "").splitlines():
        m = re.match(r"^###\s+(.*\S)\s*$", line)
        if m:
            key = m.group(1).strip().lower()
            out[key] = []
        elif key is not None:
            out[key].append(line)
    return {k: "\n".join(v).strip() for k, v in out.items()}


def field(sec, prefix):
    for k, v in sec.items():
        if k.startswith(prefix) and v and v != "_No response_":
            return v
    return ""


def clip(s, n):
    s = re.sub(r"\s+", " ", s).strip()
    return s if len(s) <= n else s[: n - 1] + "…"


def title_info(title):
    """(name text, mc) from "[Compat] <Name> <Version> (<MC>)"; ('', '') for an unfilled template title."""
    m = re.match(r"^\s*\[compat\]\s*(.*)$", title or "", re.I)
    if not m:
        return "", ""
    t = m.group(1)
    if rn.PLACEHOLDER.search(t):
        return "", ""
    return t, rn.mc_in(t)


def form_status(sec):
    text = field(sec, "result").lower()
    return next((v for k, v in STATUS if text.startswith(k)), None)


def status_of(issue, sec):
    """(status, basis, note) or None when the issue is left out."""
    names = {l["name"].lower() if isinstance(l, dict) else str(l).lower() for l in issue.get("labels", [])}
    state, reason = issue.get("state"), issue.get("state_reason")
    if state == "closed" and reason in SKIP_REASONS:
        return None
    for lab, st in LABELS.items():
        if lab in names:
            return st, "label", ""
    if state == "closed" and reason in ("completed", None):
        return "works", "closed", "closed as fixed"
    st = form_status(sec)
    return (st, "form", "") if st else None


def build_report(issue, known, aliases, label_dates=None):
    if "pull_request" in issue:
        return None
    sec = sections(issue.get("body"))
    t_name, t_mc = title_info(issue.get("title"))
    form_mod = clip(field(sec, "mod"), 120)
    if not sec and not t_name:
        return None  # a maintainer's bug issue, not a player report
    if t_name and rn.norm(rn.clean(t_name)) in rn.SKIP_NAMES:
        return None  # "Multiple mods": not one mod's result
    got = status_of(issue, sec)
    if not got:
        return None
    status, basis, note = got
    form_mc = rn.mc_in(field(sec, "legacy minecraft version"))
    mc = form_mc or t_mc or rn.mc_in(form_mod)
    # the title is usually the cleaner text; the form field often is a jar file name
    name, reported, mc = rn.resolve([t_name, form_mod], mc, known, aliases)
    name = clip(name, 80)
    if not name or rn.PLACEHOLDER.search(name):
        return None
    names = {l["name"].lower() for l in issue.get("labels", [])}
    date = (label_dates or {}).get(issue["number"]) or ((issue.get("closed_at") or "")[:10] if basis == "closed" else "") or issue["created_at"][:10]
    link = field(sec, "download link")
    r = {
        "issue": issue["number"],
        "mod": name,
        "reported_as": clip(re.sub(r"[<>]", "", reported), 80),
        "mc": mc or "?",
        "status": status,
        "basis": basis,
        "details": clip(field(sec, "what works"), 400),
        "lc": clip(field(sec, "legacy connector version"), 40) if basis == "form" else "",
        "neoforge": clip(field(sec, "neoforge version"), 20),
        "link": link if re.match(r"^https?://", link) else "",
        "date": date,
        "open": issue.get("state") == "open",
    }
    if note:
        r["note"] = note
    if RETEST in names:
        r["awaiting_retest"] = True
    return r


def label_dates_of(repo, issues):
    """Date of the newest status label of each issue that has one (the date the status was set), from the issue events."""
    out = {}
    for i in issues:
        labs = [l["name"].lower() for l in i.get("labels", [])]
        if not any(l in LABELS for l in labs):
            continue
        try:
            raw = subprocess.run(["gh", "api", "--paginate", f"repos/{repo}/issues/{i['number']}/events?per_page=100"], check=True, capture_output=True, text=True, encoding="utf-8", errors="replace").stdout
            ev = json.loads(re.sub(r"\]\s*\[", ",", raw)) if raw.strip() else []
        except Exception:
            continue
        ds = [e["created_at"][:10] for e in ev if e.get("event") == "labeled" and (e.get("label") or {}).get("name", "").lower() in LABELS]
        if ds:
            out[i["number"]] = max(ds)
    return out


def build(issues, known, aliases, label_dates=None):
    reports = [r for r in (build_report(i, known, aliases, label_dates) for i in issues) if r]
    reports.sort(key=lambda r: r["issue"])
    return reports


def main():
    repo = sys.argv[1] if len(sys.argv) > 1 else "KyleBeep/Legacy-Connector"
    out = pathlib.Path(__file__).resolve().parents[2] / "docs" / "data" / "reports.json"
    raw = subprocess.run(
        ["gh", "api", "--paginate", f"repos/{repo}/issues?labels=compatibility&state=all&per_page=100"],
        check=True, capture_output=True, text=True, encoding="utf-8", errors="replace").stdout
    # --paginate concatenates JSON arrays: "][" -> ","
    issues = json.loads(re.sub(r"\]\s*\[", ",", raw)) if raw.strip() else []
    issues = [i for i in issues if "pull_request" not in i]
    reports = build(issues, rn.known_names(), rn.load_aliases(), label_dates_of(repo, issues))
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({"reports": reports}, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(reports)} report(s) of {len(issues)} issue(s) -> {out}")


if __name__ == "__main__":
    main()
