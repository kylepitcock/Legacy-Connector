#!/usr/bin/env python3
"""Name and version resolution of player reports (used by build_reports.py and the tests).

A report's mod name is free text ("Thaumcraft 4.2.3.5", "Thaumcraft-1.7.10-4.2.3.5", "aether-1.7.10-1.6.jar", "<Advanced Lightsabers>").
resolve() turns it into the name the site lists for that Minecraft version (docs/data/mods.json), so a report is one more entry of the
tested mod's row instead of a row of its own. Rules, in this order (names are compared with every non-alphanumeric character removed, lower case):
  1. clean the text: angle brackets, ".jar", legacy-connector/loader/"Minecraft" words, MC-version fragments and version numbers go away;
  2. an alias (tools/compat/report-aliases.tsv) for the cleaned text wins (names no rule can find, e.g. IC2 -> IndustrialCraft 2);
  3. exact match with a name listed for that Minecraft version;
  4. else the longest listed name that starts the cleaned text (at least 5 characters, and covering 80 percent of it when the rest of the
     text is words) or appears inside it (at least 10 characters), compared word by word, so "Morph" never swallows "Morphing Tools";
  5. else the cleaned text itself is the name (a mod nobody tested yet).
"""
import json, pathlib, re

HERE = pathlib.Path(__file__).resolve().parent
DOCS_DATA = HERE.parents[1] / "docs" / "data"
ALIASES = HERE / "report-aliases.tsv"
# keep in step with SUPPORTED + PLANNED of docs/assets/site.js (test_site_data.py checks it)
MC_VERSIONS = ["1.7.10", "1.12.2", "1.6.4", "1.5.2", "1.4.7", "1.2.5", "b1.7.3", "1.20.1", "1.19.2", "1.18.2", "1.16.5"]
PLACEHOLDER = re.compile(r"mod name|mod version|legacy minecraft version", re.I)
NOISE = {"mod", "mods", "jar", "forge", "neoforge", "fabric", "minecraft", "mc", "connector", "legacyconnector", "nightly", "version", "snapshot", "the mod", "modpack"}
VERSIONISH = re.compile(r"(?:v|x|rv|r|b|pr|pre|beta|alpha|build)?\d[\w.,+]*$", re.I)
VERSIONISH_PREFIXED = re.compile(r"(?:v|x|rv|r|b|pr|pre|beta|alpha|build|fix|ex)\d[\w.,+]*$|[a-z]{1,2}\d{3,}\w*$|[a-z]{1,3}\d+(?:\.\d+)+\w*$", re.I)
# words that trail a name without being part of it ("Portal Gun beta fix 1", "Forestry for Minecraft")
TRAILING = {"-", "+", "and", "for", "beta", "alpha", "fix", "final", "release", "snapshot", "pre", "rc", "lf", "uhh"}
SKIP_NAMES = {"multiple", "various", "modpack", "none", "unknown"}


def norm(s):
    return re.sub(r"[^a-z0-9]+", "", str(s or "").lower())


def mc_in(text):
    """The Minecraft version named in text (a range or '(Forge)' suffix is fine), '' when none."""
    t = str(text or "")
    if re.search(r"beta\s*1\.7\.3|\bb1\.7\.3\b", t, re.I):
        return "b1.7.3"
    hits = []
    for v in MC_VERSIONS:
        if v.startswith("b"):
            continue
        m = re.search(r"(?<![\d.])%s(?![\d]|\.\d)" % re.escape(v), t.replace(",", "."))
        if m:
            hits.append((m.start(), v))
    if not hits:
        return ""
    # "1.8 - 1.12.2": the newest named supported/planned version; otherwise the first one named
    return min(hits)[1]


def _paren(m):
    """A parenthesised group goes when it only holds a Minecraft version, version numbers or loader words; a name part like "(FNAF Management Wanted)" stays."""
    inner = m.group(0)[1:-1]
    rest = re.sub(r"forge|fabric|beta|alpha|legacy|connector|nightly|minecraft|mc|jar|[\d.,\-_ v]|legacyconnector", "", inner, flags=re.I)
    return " " if mc_in(inner) or not rest else m.group(0)


def clean(text, keep_small_numbers=True):
    """Strips brackets, '.jar', loader words, MC versions and version numbers. keep_small_numbers keeps a lone 1-2 digit number ("IndustrialCraft 2")."""
    t = str(text or "")
    t = re.sub(r"[<>\"]", " ", t)
    t = re.sub(r"\.jar\b", " ", t, flags=re.I)
    t = re.sub(r"legacy\s*connector[\w.\-]*", " ", t, flags=re.I)
    t = re.sub(r"legacy minecraft|legacyconnector[\w.\-]*|neoforge[\w.\-]*", " ", t, flags=re.I)
    t = re.sub(r"\([^()]*\)", _paren, t)
    t = re.sub(r"(?<![\d.])(?:b|beta\s*)?1\.(?:7\.10|12\.2|6\.4|5\.2|4\.7|2\.5|7\.3|20\.1|19\.2|18\.2|16\.5)(?![\d])", " ", t, flags=re.I)
    t = re.sub(r"(?<=[A-Za-z])_(?=[A-Za-z])", " ", t)
    t = re.sub(r"[_]", " ", t)
    t = re.sub(r"-\.(?=\d)", " ", t)
    t = re.sub(r"-(?=\d)|(?<=\d)-", " ", t)  # jar names: Name-1.2.3-extra
    toks = []
    for tok in t.split():
        tok = tok.strip(".,;:+()[]{}\"'-")
        if not tok or tok.lower() in NOISE or tok.lower().split(".")[0] in NOISE:
            continue
        if VERSIONISH_PREFIXED.fullmatch(tok):
            continue
        if VERSIONISH.fullmatch(tok):
            if keep_small_numbers and re.fullmatch(r"\d{1,2}", tok):
                toks.append(tok)
            continue
        toks.append(tok)
    while toks and (toks[-1].lower() in NOISE | TRAILING or (toks[-1].isdigit() and (not keep_small_numbers or (len(toks) > 1 and toks[-2].lower() in TRAILING)))):
        toks.pop()
    out = " ".join(toks).strip(" -+&")
    return out


def load_aliases(path=ALIASES):
    """{normalised alias: [canonical name, ...]} (first listed name that exists for the Minecraft version wins)."""
    out = {}
    if pathlib.Path(path).exists():
        for line in pathlib.Path(path).read_text(encoding="utf-8").splitlines():
            if not line.strip() or line.startswith("#"):
                continue
            parts = line.split("\t")
            if len(parts) >= 2:
                out[norm(parts[0])] = [p.strip() for p in parts[1].split("|") if p.strip()]
    return out


def known_names(mods_json=None, mc=None):
    """{mc: {normalised: canonical}} from the listed mods; the most frequent spelling is the canonical one."""
    p = pathlib.Path(mods_json) if mods_json else DOCS_DATA / "mods.json"
    data = json.loads(p.read_text(encoding="utf-8"))
    count = {}
    for e in data.get("mods", []):
        v = mc_in(e.get("mc") or "1.7.10") or e.get("mc") or "1.7.10"
        n = e.get("name") or ""
        if len(norm(n)) < 2:
            continue
        count.setdefault(v, {}).setdefault(norm(n), {}).setdefault(n, 0)
        count[v][norm(n)][n] += 1
    return {v: {k: max(sp.items(), key=lambda kv: (kv[1], " " in kv[0], kv[0]))[0] for k, sp in d.items()} for v, d in count.items()}


def _windows(toks):
    for i in range(len(toks)):
        for j in range(len(toks), i, -1):
            yield i, j


def base(n):
    """A normalised name without a leading 'the' and a trailing 'mod' ("The Erebus" = "Erebus", "Starminer" = "Starminer Mod")."""
    b = re.sub(r"^the(?=.{4})", "", n)
    return re.sub(r"mod$", "", b) if len(b) > 7 else b


def match(cleaned, names):
    """Rules 3 and 4 of the module doc against {normalised: canonical}; None when nothing fits."""
    n = norm(cleaned)
    if n in names:
        return names[n]
    by_base = {}
    for k, v in names.items():
        by_base.setdefault(base(k), v)
    if base(n) in by_base and len(base(n)) >= 5:
        return by_base[base(n)]
    toks = cleaned.split()
    best = None
    total = len(n)
    for i, j in _windows(toks):
        w = norm("".join(toks[i:j]))
        if w not in names or w == n:
            continue
        L = len(w)
        if i == 0:
            rest_words = [t for t in toks[j:] if re.search(r"[A-Za-z]{2,}", t)]
            if L < 5 or (rest_words and L < 0.8 * total):
                continue
        elif L < 10:
            continue
        cand = (L, i == 0, names[w])
        if best is None or cand[:2] > best[:2]:
            best = cand
    return best[2] if best else None


def _alias_hit(c, names, aliases):
    """Alias of the whole cleaned text or of its first words; the first target listed for the version, else the first target as written."""
    toks = c.split()
    for j in range(len(toks), 0, -1):
        targets = aliases.get(norm("".join(toks[:j])))
        if targets and (j == len(toks) or True):
            return next((names[norm(t)] for t in targets if norm(t) in names), None), targets[0], j == len(toks)
    return None, None, False


def resolve(candidates, mc, known, aliases=None):
    """candidates: reporter texts, best first. Returns (canonical name, reported_as, mc). mc '' = unknown: the name's only listed version is taken.
    Two passes over all candidates: first exact matches and aliases of the whole text (the most specific evidence), then the fuzzy ones."""
    aliases = aliases if aliases is not None else {}
    reported = next((c.strip() for c in candidates if c and c.strip()), "")
    versions = [mc] if mc else MC_VERSIONS
    cleaned = []
    for text in candidates:
        for keep in (True, False):
            c = clean(text, keep) if text and text.strip() else ""
            if c and norm(c) not in SKIP_NAMES:
                cleaned.append(c)
    for strict in (True, False):
        for c in cleaned:
            hits, literal = {}, None
            for v in versions:
                names = known.get(v, {})
                if strict:
                    hit = names.get(norm(c))
                    if not hit:
                        listed, target, whole = _alias_hit(c, names, aliases)
                        hit = listed
                        if target and whole and not listed:
                            literal = target
                else:
                    listed, target, whole = _alias_hit(c, names, aliases)
                    hit = listed or match(c, names)
                    if not hit and target and not literal:
                        literal = target
                if hit:
                    hits[v] = hit
            if hits:
                if mc:
                    return hits[mc], reported, mc
                v = next(iter(hits))
                return hits[v], reported, v if len(hits) == 1 else ""
            if literal:
                return literal, reported, mc
    return (cleaned[0] if cleaned else ""), reported, mc
