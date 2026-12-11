/* Legacy Connector compatibility site. Single page, hash routes: #/ (search, filters in the query), #/mod/<mc>/<name>, #/automated[/<mc>], #/resources[/<mc>], #/about.
   Data: data/mods.json, data/reports.json, data/probe.json (fixed formats). window.LC_PRELOAD = {mods, reports, probe} skips fetching (tests). */
(function () {
  "use strict";
  var REPO = "KyleBeep/Legacy-Connector";
  var LABEL = { perfect: "Fully playable", playable: "Mostly playable", works: "Basics work", partial: "Partly working", loads: "Starts and loads", fails: "Does not start", crashes: "Crashes the game", untested: "Not tested",
                 native: "Use the native 1.21.1 version", engine: "Engine mod: not needed" };
  var TIER = ["community", "maintainer", "client", "corpus", "probe"];
  var ORDER = ["perfect", "playable", "works", "partial", "loads", "fails", "crashes"];
  // Two statuses are not ratings: they are in no percentage and in no version card's "N mods". "native": a native NeoForge 1.21.1 version of the mod exists (1.20.1 jars).
  // "engine": a renderer/performance/patch mod the layer never hosts by design (loader/.../engine-mods.tsv, every version). Both stay searchable.
  var EXTRA = ["native", "engine"];
  var HOSTED_OK = ["perfect", "playable", "works", "partial"]; // a better-sourced result that says the mod really runs when hosted outranks "engine"/"native"
  function counted(s) { return EXTRA.indexOf(s) < 0; }
  // legacy Minecraft versions with a tab: supported ones first, planned ones greyed out until they have data
  var SUPPORTED = ["1.7.10", "1.12.2"];
  var PLANNED = ["1.6.4", "1.5.2", "1.4.7", "1.2.5", "b1.7.3", "1.20.1", "1.19.2", "1.18.2", "1.16.5"]; // roadmap order (docs/wiki/Version-Roadmap.md)
  // Plain-language result categories of the automated check (probe.py "kind"). "unresolved" is the older, unsplit cause of runs made before the split.
  var KINDS = [
    { key: "links", label: "Ready to test", color: "var(--links)", hint: "translates, and nothing it needs is missing" },
    { key: "soft", label: "Starts, optional parts off", color: "var(--soft)", hint: "unresolved references only in code nothing runs at startup (optional integrations that are off)" },
    { key: "stubs", label: "Partly placeholder", color: "var(--stubs)", hint: "translates, but 10+ of its features are empty placeholders" },
    { key: "gap_shim", label: "Missing game features", color: "var(--gap-shim)", hint: "needs old Minecraft/Forge features we have not built yet" },
    { key: "gap_mod", label: "Needs another mod", color: "var(--gap-mod)", hint: "depends on another mod's code that is not available or does not match" },
    { key: "gap_lib", label: "Needs removed code", color: "var(--gap-lib)", hint: "uses old Java/library code that no longer exists" },
    { key: "gap_version", label: "Built for another Minecraft version", color: "var(--gap-version)", hint: "built for a Minecraft release the layer has no obfuscation table for (for example 1.6.2/1.6.3)" },
    { key: "unresolved", label: "Has missing pieces", color: "var(--unresolved)", hint: "something it needs is missing (older runs, cause not split)" },
    { key: "obsolete", label: "Not needed", color: "var(--obsolete)", hint: "libraries replaced by their native 1.21.1 build (older runs) and Fabric/Quilt jars the layer never translates" }
  ];
  // not slices of the pie: in no percentage (shown under it, still filterable)
  var UNCOUNTED = [
    { key: "native", label: "Use the native 1.21.1 version", color: "var(--native)", hint: "a NeoForge 1.21.1 version of this mod exists (Modrinth)" },
    { key: "engine", label: "Engine mod: not needed", color: "var(--engine)", hint: "performance, renderer and patch mods the layer never hosts by design" }
  ];
  var RESLABEL = { links: "Ready", soft: "Optional parts off", native: "Native 1.21.1", engine: "Engine mod", stubs: "Placeholder", gap_shim: "Game features", gap_mod: "Other mod", gap_lib: "Old code", gap_version: "Other version", unresolved: "Missing", obsolete: "Not needed" };
  // everything except "not needed" is a mod the layer has to handle; only "links" counts as ready
  function missingCount(c) { return (c.gap_shim || 0) + (c.gap_mod || 0) + (c.gap_lib || 0) + (c.gap_version || 0) + (c.unresolved || 0); }
  var PAGE_MODS = 80, PAGE_PROBE = 100, HISTORY_SHOWN = 8;

  var state = { route: "search", p: {}, q: "", mc: "", status: "all", sort: "relevance", all: [], modsShown: PAGE_MODS,
                runs: [], res: {}, rmc: "", rq: "", rfilter: "layer", rShown: 40, pmc: "", psrc: {}, run: null, kind: "all", pq: "", psort: "name", pShown: PAGE_PROBE, histAll: false, loaded: false };

  // ---------- utils ----------
  function $(id) { return document.getElementById(id); }
  // phone layout: a table with class "stack" shows each row as a card, every cell labelled with its column header
  function stackTable(table) {
    table.className = "stack";
    var heads = Array.prototype.map.call(table.querySelectorAll("thead th"), function (h) { return h.textContent; });
    Array.prototype.forEach.call(table.querySelectorAll("tbody tr"), function (tr) {
      Array.prototype.forEach.call(tr.children, function (td, i) { td.setAttribute("data-label", heads[i] || ""); });
    });
    return table;
  }
  function el(tag, cls, text) { var e = document.createElement(tag); if (cls) e.className = cls; if (text != null) e.textContent = text; return e; }
  function svg(tag, attrs) { var e = document.createElementNS("http://www.w3.org/2000/svg", tag); for (var k in attrs) e.setAttribute(k, attrs[k]); return e; }
  function norm(s) { return String(s || "").toLowerCase().replace(/[^a-z0-9]+/g, ""); }
  function safeLink(url) { return /^https?:\/\//i.test(url || "") ? url : ""; }
  // option labels of the "legacy-version" dropdown of .github/ISSUE_TEMPLATE/compatibility_report.yml (GitHub prefills a dropdown from a matching label)
  var FORM_VERSION = { "1.7.10": "1.7.10", "1.12.2": "1.12.2", "1.6.4": "1.6.4 (in development)", "1.5.2": "1.5.2 (planned)", "1.4.7": "1.4.7 (planned)", "1.20.1": "1.20.1 (Forge)",
    "1.19.2": "1.19.2 (planned)", "1.18.2": "1.18.2 (planned)", "1.16.5": "1.16.5 (planned)", "1.2.5": "1.2.5 (experimental, opt-in)", "b1.7.3": "Beta 1.7.3 (alpha, ModLoader)" };
  function reportUrl(name, mc) {
    var u = "https://github.com/" + REPO + "/issues/new?template=compatibility_report.yml";
    if (name) u += "&mod=" + encodeURIComponent(name) + "&title=" + encodeURIComponent("[Compat] " + name + (mc ? " (" + mc + ")" : ""));
    if (mc && FORM_VERSION[mc]) u += "&legacy-version=" + encodeURIComponent(FORM_VERSION[mc]);
    return u;
  }
  function ext(a, href) { a.href = href; a.target = "_blank"; a.rel = "noopener"; return a; }
  // "1.8 - 1.12.2" or "1.7.10 (forge)" -> the version a report is filed under; unknown text stays empty
  function mcOf(s) {
    s = String(s || "");
    var known = SUPPORTED.concat(PLANNED);
    for (var i = 0; i < known.length; i++) if (s.indexOf(known[i]) >= 0) return known[i];
    return "";
  }
  function rank(status) { var i = ORDER.indexOf(status); return i < 0 ? ORDER.length : i; }
  function byVersion(a, b) {
    var x = a.split("."), y = b.split(".");
    for (var i = 0; i < Math.max(x.length, y.length); i++) { var d = (+x[i] || 0) - (+y[i] || 0); if (d) return d; }
    return 0;
  }
  // "native" and "engine" are in none of these: the counts of a run are of the mods the layer has to handle
  function total(c) { return (c.links || 0) + (c.soft || 0) + (c.stubs || 0) + missingCount(c) + (c.obsolete || 0); }
  function applicable(c) { return (c.links || 0) + (c.soft || 0) + (c.stubs || 0) + missingCount(c); }
  function rate(c) { var a = applicable(c); return a ? 100 * ((c.links || 0) + (c.soft || 0)) / a : 0; }
  function pct(n, t) { return t ? (100 * n / t).toFixed(1) + "%" : "0%"; }

  // ---------- theme ----------
  function setTheme(t, save) {
    document.documentElement.setAttribute("data-theme", t);
    var b = $("theme");
    if (b) b.setAttribute("aria-label", t === "dark" ? "Switch to light theme" : "Switch to dark theme");
    if (save) { try { localStorage.setItem("lc-theme", t); } catch (e) {} }
  }

  // ---------- tabs (roving tabindex, arrow keys) ----------
  // items: [{id, label, count, disabled, title}]
  function makeTabs(box, items, current, onSelect, panelId) {
    box.textContent = "";
    items.forEach(function (it) {
      var b = el("button", "tab", it.label);
      b.type = "button";
      b.setAttribute("role", "tab");
      b.dataset.id = it.id;
      if (it.count != null) b.appendChild(el("small", null, String(it.count)));
      if (it.title) b.title = it.title;
      if (panelId) b.setAttribute("aria-controls", panelId);
      if (it.disabled) { b.disabled = true; b.setAttribute("aria-disabled", "true"); }
      else {
        b.setAttribute("aria-selected", String(it.id === current));
        b.tabIndex = it.id === current ? 0 : -1;
        b.onclick = function () { onSelect(it.id); };
      }
      box.appendChild(b);
    });
    box.onkeydown = function (e) {
      if (e.key !== "ArrowRight" && e.key !== "ArrowLeft" && e.key !== "Home" && e.key !== "End") return;
      var tabs = Array.prototype.filter.call(box.querySelectorAll("[role=tab]"), function (t) { return !t.disabled; });
      var i = tabs.indexOf(document.activeElement);
      if (i < 0) return;
      i = e.key === "Home" ? 0 : e.key === "End" ? tabs.length - 1 : (i + (e.key === "ArrowRight" ? 1 : -1) + tabs.length) % tabs.length;
      e.preventDefault();
      tabs[i].focus();
      tabs[i].click();
      var again = box.querySelector("[role=tab][data-id='" + tabs[i].dataset.id + "']");
      if (again) again.focus();
    };
  }

  // ---------- merge of mod sources (ranking logic) ----------
  // one row per mod and legacy version: the same mod name can have a different result on 1.7.10 and 1.12.2
  function merge(maintainer, community) {
    var byKey = {}, withMc = {};
    function slot(name, mc) {
      var k = norm(name) + "|" + mc;
      if (!byKey[k]) byKey[k] = { name: name, mc: mc, entries: [] };
      return byKey[k];
    }
    maintainer.forEach(function (m) {
      var mc = mcOf(m.mc) || "1.7.10";
      withMc[norm(m.name) + "|" + mc] = true;
      slot(m.name, mc).entries.push({ source: m.source || "maintainer", version: m.version, mc: mc, status: m.status, notes: m.notes || "", date: m.date, nativeUrl: safeLink(m.nativeUrl) });
    });
    community.forEach(function (r) {
      var mc = mcOf(r.mc);
      if (!mc) {
        // no usable version in the report: file it where the mod already is, else under 1.7.10 (the first supported version)
        mc = SUPPORTED.filter(function (v) { return withMc[norm(r.mod) + "|" + v]; })[0] || "1.7.10";
      }
      slot(r.mod, mc).entries.push({ source: "community", version: "", mc: mc, status: r.status, notes: r.details, issue: r.issue,
        date: r.date, lc: r.lc, link: safeLink(r.link), open: r.open, awaitingRetest: !!r.awaiting_retest, reportedAs: r.reported_as || "", note: r.note || "" });
    });
    return Object.keys(byKey).map(function (k) {
      var m = byKey[k];
      // WHICH ENTRY DECIDES A ROW (one rule, newest result wins):
      //  1. Standing of a source, best first: TIER = player report, maintainer, in-game test (client), startup test (corpus), offline check (probe).
      //     The best tier that has an entry is the winning tier, with ONE exception:
      //  2. a player report is not final: when a maintainer or in-game entry is NEWER than every report (a fix landed after the report, the "awaiting
      //     retest" case) the newer maintainer/in-game result decides instead. Startup tests and offline checks never override a report
      //     (they only show that a mod loads).
      //  3. Inside the winning tier the NEWEST entry decides, not the most common status; entries of the same date: the better status.
      //     (The compaction of mods.json keeps one entry per mod version and source, so old repeated results cannot outvote a new one.)
      // The entry that decides gives the status, the date, the "by ..." text and the Legacy Connector version shown on the row.
      var pool = [], tierUsed = "";
      var reports = m.entries.filter(function (e) { return e.source === "community"; });
      if (reports.length) {
        var lastReport = reports.reduce(function (d, e) { return (e.date || "") > d ? e.date : d; }, "");
        var newer = m.entries.filter(function (e) { return (e.source === "maintainer" || e.source === "client") && (e.date || "") > lastReport; });
        if (newer.length) {
          tierUsed = newer.some(function (e) { return e.source === "maintainer"; }) ? "maintainer" : "client";
          pool = newer.filter(function (e) { return e.source === tierUsed; });
        }
      }
      if (!pool.length) TIER.some(function (tier) {
        pool = m.entries.filter(function (e) { return e.source === tier; });
        tierUsed = tier;
        return pool.length > 0;
      });
      function newestFirst(a, b) { return (b.date || "").localeCompare(a.date || "") || rank(a.status) - rank(b.status); }
      var decider = pool.slice().sort(newestFirst)[0] || null;
      m.status = decider ? decider.status : "untested";
      // an engine/performance mod is never hosted: that outranks a probe or startup-test result, but not a rating that says it really runs when hosted
      var eng = m.entries.filter(function (e) { return e.status === "engine"; })[0];
      if (eng && !(HOSTED_OK.indexOf(m.status) >= 0 && tierUsed !== "probe" && tierUsed !== "corpus")) { m.status = "engine"; tierUsed = eng.source; decider = eng; }
      m.nativeUrl = (m.entries.filter(function (e) { return e.nativeUrl; })[0] || {}).nativeUrl || "";
      // the maintainer's survival-ready verdict ("perfect") outranks a plain Works from any tier
      var better = m.entries.filter(function (e) { return e.source === "maintainer" && e.status === (m.status === "works" || m.status === "playable" ? "perfect" : "playable"); }).sort(newestFirst)[0];
      if (better && ((m.status === "works" || m.status === "playable") && better.status === "perfect" || m.status === "works" && better.status === "playable")) { m.status = better.status; decider = better; }
      m.entries.sort(function (a, b) { return TIER.indexOf(a.source) - TIER.indexOf(b.source) || (b.date || "").localeCompare(a.date || ""); });
      m.basis = tierUsed;
      m.decider = decider;
      // a fix is released and the reporter has not confirmed it yet (label "awaiting retest"): badge when the report decides, a note when a newer result replaced it
      m.awaitingRetest = !!(decider && decider.source === "community" && decider.awaitingRetest);
      m.retestPending = !m.awaitingRetest && reports.some(function (e) { return e.awaitingRetest; });
      m.newest = m.entries.reduce(function (d, e) { return (e.date || "") > d ? e.date : d; }, "");
      return m;
    });
  }

  // ---------- how fresh a rating is ----------
  // "by ..." wording of the entry that decides a row: three kinds of evidence a reader can tell apart
  var BY = { community: "by player report", maintainer: "by in-game test", client: "by in-game test", corpus: "by automated check", probe: "by automated check" };
  // the Legacy Connector version of an entry: the report's own, else the version of the automated run of that day (probe runs carry it)
  function lcOf(e) {
    if (!e) return "";
    if (e.lc) return e.lc;
    if (e.source !== "probe" && e.source !== "corpus") return "";
    var r = state.runs.filter(function (x) { return x.mc === e.mc && x.date === e.date && x.version; })[0];
    return r ? r.version : "";
  }
  function checkedText(m, short) {
    var e = m.decider;
    if (!e) return "";
    var lc = lcOf(e);
    if (short) return (e.date ? "checked " + e.date : "date unknown") + " · " + (BY[e.source] || "").replace("by ", "");
    return "Last checked " + (e.date || "(date unknown)") + (lc ? ", Legacy Connector " + lc : "") + ", " + (BY[e.source] || "by test") + ".";
  }

  function versionsWithData() { var seen = {}; state.all.forEach(function (m) { seen[m.mc] = true; }); return seen; }
  function tabMods() { return state.all.filter(function (m) { return m.mc === state.tab; }); }
  // Runs come from different jar populations ("source": the maintainer's corpus, MCArchive, Modrinth in CI, none = local). They are never mixed:
  // the page shows one source per Minecraft version (the one whose latest run has the most mods unless the reader picks another),
  // so a small run of one source does not look like a collapse of a large run of another.
  function sourceOf(r) { return r.source || "local"; }
  function runsOfSource(mc, src) {
    return state.runs.filter(function (r) { return r.mc === mc && sourceOf(r) === src; })
      // newest first; on the same day and version the larger population leads
      .sort(function (a, b) { return (b.date || "").localeCompare(a.date || "") || byVersion(b.version || "0", a.version || "0") || total(b.counts) - total(a.counts); });
  }
  // every jar a run looked at, native and engine mods included (they are not in total())
  function jarsIn(c) { return total(c) + (c.native || 0) + (c.engine || 0); }
  function sourcesOf(mc) {
    var seen = {};
    state.runs.forEach(function (r) { if (r.mc === mc) seen[sourceOf(r)] = 1; });
    return Object.keys(seen).sort(function (a, b) {
      var ra = runsOfSource(mc, a)[0], rb = runsOfSource(mc, b)[0];
      return jarsIn(rb.counts) - jarsIn(ra.counts) || (rb.date || "").localeCompare(ra.date || "") || (a < b ? -1 : 1);
    });
  }
  function sourceFor(mc) {
    var srcs = sourcesOf(mc), want = state.psrc[mc];
    return srcs.indexOf(want) >= 0 ? want : srcs[0];
  }
  function runsOf(mc) { return runsOfSource(mc, sourceFor(mc)); }
  function probeVersions() { return Array.from(new Set(state.runs.map(function (r) { return r.mc; }))).sort(byVersion); }

  // ---------- routing ----------
  // Routes (hash): #/ (search; filters in the query: #/?q=thaum&mc=1.7.10&s=works), #/mod/<mc>/<name>, #/automated[/<mc>],
  // #/resources[/<mc>], #/about. Old links keep working: #/mods[/<mc>] and #<mc> open the search filtered to that version.
  function parseHash() {
    var raw = (location.hash || "").replace(/^#\/?/, "");
    var qi = raw.indexOf("?"), qs = "", path = raw;
    if (qi >= 0) { path = raw.slice(0, qi); qs = raw.slice(qi + 1); }
    function dec(s) { try { return decodeURIComponent(s); } catch (e) { return s; } }
    var parts = path.split("/").filter(Boolean);
    var params = {};
    qs.split("&").forEach(function (kv) { if (!kv) return; var i = kv.indexOf("="); params[dec(kv.slice(0, i < 0 ? kv.length : i).replace(/\+/g, " "))] = i < 0 ? "" : dec(kv.slice(i + 1).replace(/\+/g, " ")); });
    if (!parts.length || parts[0] === "search") return { route: "search", mc: params.mc || "", q: params.q || "", s: params.s || "", sort: params.sort || "" };
    if (/^(b?\d)/.test(parts[0])) return { route: "search", mc: dec(parts[0]), q: "", s: "", sort: "" }; // legacy links: #1.12.2
    var r = parts[0];
    if (r === "mods") return { route: "search", mc: dec(parts[1] || ""), q: params.q || "", s: "", sort: "" };
    if (r === "mod") return { route: "mod", mc: dec(parts[1] || ""), name: dec(parts.slice(2).join("/")) };
    if (["automated", "resources", "about"].indexOf(r) >= 0) return { route: r, mc: dec(parts[1] || "") };
    return { route: "search", mc: "", q: "", s: "", sort: "" };
  }
  function enc(s) { return encodeURIComponent(s).replace(/%20/g, "+"); }
  function searchHash() {
    var p = [];
    if (state.q.trim()) p.push("q=" + enc(state.q.trim()));
    if (state.mc) p.push("mc=" + enc(state.mc));
    if (state.status !== "all") p.push("s=" + state.status);
    if (state.sort !== "relevance") p.push("sort=" + state.sort);
    return "#/" + (p.length ? "?" + p.join("&") : "");
  }
  function replaceHash(h) {
    if (history.replaceState) history.replaceState(null, "", location.pathname + location.search + h); else location.hash = h;
  }
  function setHash(route, mc) { replaceHash("#/" + route + (mc ? "/" + mc : "")); }
  function modHref(m) { return "#/mod/" + encodeURIComponent(m.mc) + "/" + encodeURIComponent(m.name); }

  var TITLES = { search: "Find a mod", mod: "Mod result", automated: "Automated checks", resources: "Missing resources", about: "How it works and how to report" };
  function applyRoute() {
    var p = parseHash();
    state.route = p.route;
    state.p = p;
    if (p.route === "search") {
      state.q = p.q || "";
      state.mc = p.mc || "";
      state.status = ORDER.concat(EXTRA).indexOf(p.s) >= 0 ? p.s : "all";
      state.sort = SORTS[p.sort] ? p.sort : "relevance";
      state.modsShown = PAGE_MODS;
      $("q").value = state.q;
      $("sort").value = state.sort;
    }
    if (state.loaded) {
      if (p.route === "resources") {
        if (p.mc && state.res[p.mc] && p.mc !== state.rmc) { state.rmc = p.mc; state.rShown = 40; }
      } else if (p.route === "automated") {
        if (p.mc && probeVersions().indexOf(p.mc) >= 0 && p.mc !== state.pmc) { state.pmc = p.mc; state.run = runsOf(p.mc)[0]; state.kind = "all"; state.pShown = PAGE_PROBE; }
      }
    }
    Array.prototype.forEach.call(document.querySelectorAll("[data-view]"), function (v) { v.hidden = v.dataset.view !== state.route; });
    var navRoute = state.route === "mod" ? "search" : state.route === "resources" ? "automated" : state.route;
    Array.prototype.forEach.call(document.querySelectorAll("#mainnav a"), function (a) {
      if (a.dataset.route === navRoute) a.setAttribute("aria-current", "page"); else a.removeAttribute("aria-current");
    });
    document.title = (state.route === "mod" && p.name ? p.name + " (MC " + p.mc + ")" : TITLES[state.route]) + " | Legacy Connector";
    if (state.loaded) { renderRoute(); window.scrollTo(0, 0); }
  }

  function renderRoute() {
    if (state.route === "search") renderSearch();
    else if (state.route === "mod") renderModPage();
    else if (state.route === "automated") renderAutomated();
    else if (state.route === "resources") renderResources();
  }

  // ---------- donut ----------
  // counts {links, unresolved, obsolete}; opts {size, R, r, interactive, active, centre, label}
  function donut(c, o) {
    var S = o.size, cx = S / 2, cy = S / 2, R = o.R, r = o.r, t = total(c);
    var root = svg("svg", { "class": o.cls || "donut", viewBox: "0 0 " + S + " " + S, role: "img",
      "aria-label": o.label || ("Share of mods per result: " + KINDS.map(function (k) { return (c[k.key] || 0) + " " + k.label.toLowerCase(); }).join(", ")) });
    var angle = -Math.PI / 2, paths = {};
    function p(rad, a) { return (cx + rad * Math.cos(a)).toFixed(2) + " " + (cy + rad * Math.sin(a)).toFixed(2); }
    if (!t) root.appendChild(svg("circle", { cx: cx, cy: cy, r: (R + r) / 2, fill: "none", stroke: "var(--line)", "stroke-width": R - r }));
    KINDS.forEach(function (k) {
      var n = c[k.key] || 0;
      if (!n) return;
      var frac = n / t, a1 = angle, a2 = angle + frac * 2 * Math.PI - (frac === 1 ? 0.0001 : 0);
      var large = a2 - a1 > Math.PI ? 1 : 0;
      var d = "M" + p(R, a1) + " A" + R + " " + R + " 0 " + large + " 1 " + p(R, a2) + " L" + p(r, a2) + " A" + r + " " + r + " 0 " + large + " 0 " + p(r, a1) + " Z";
      var path = svg("path", { d: d, fill: k.color });
      var title = svg("title", {}); title.textContent = k.label + ": " + n + " (" + pct(n, t) + ")";
      path.appendChild(title);
      if (o.interactive) {
        path.setAttribute("tabindex", "0"); path.setAttribute("role", "button");
        path.setAttribute("aria-label", k.label + ": " + n + " (" + pct(n, t) + "). Filter the list.");
        path.onclick = function () { o.interactive(k.key); };
        path.onkeydown = function (e) { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); o.interactive(k.key); } };
        if (o.active && o.active !== "all" && o.active !== k.key) path.setAttribute("class", "dim");
      }
      root.appendChild(path);
      paths[k.key] = path;
      angle += frac * 2 * Math.PI;
    });
    if (o.centre !== false) {
      var big = svg("text", { x: cx, y: cy + (o.sub ? 4 : 6), "text-anchor": "middle", "font-size": o.big || 30 });
      big.textContent = t ? Math.round(rate(c)) + "%" : "n/a";
      root.appendChild(big);
      if (o.sub) {
        var sub = svg("text", { x: cx, y: cy + 24, "text-anchor": "middle", "font-size": 12, "class": "sub" });
        sub.textContent = o.sub;
        root.appendChild(sub);
      }
    }
    return root;
  }

  function stackBar(c) {
    var t = total(c), bar = el("div", "bar");
    bar.setAttribute("role", "img");
    bar.setAttribute("aria-label", KINDS.map(function (k) { return pct(c[k.key] || 0, t) + " " + k.label.toLowerCase(); }).join(", "));
    KINDS.forEach(function (k) { var s = el("span"); s.style.width = (t ? 100 * (c[k.key] || 0) / t : 0) + "%"; s.style.background = k.color; bar.appendChild(s); });
    return bar;
  }

  // ---------- legend ----------
  function legendNode(open) {
    var d = el("details", "legend" + (open ? " open" : ""));
    if (open) d.open = true;
    d.appendChild(el("summary", null, "What the ratings mean"));
    var tiers = el("div", "tiers");
    [["perfect", "You can play it in survival. The maintainer played it and only small problems are known."],
     ["playable", "Played in survival and most of it works. Some mechanics or abilities are known to be broken or were not tried."],
     ["works", "The basics work: its blocks, items and mobs showed up and behaved in a test (by hand, or by the in-game test that found problems in under 10% of them). Deeper mechanics were not checked."],
     ["partial", "It loads and you can use part of it, but some features are known to be broken."],
     ["loads", "It starts without errors and its content passes the startup check. It has not been play-tested yet, so no problems are known."],
     ["fails", "The game starts but the mod is disabled because it failed while loading."],
     ["crashes", "Using it takes the whole game down."],
     ["native", "A native NeoForge 1.21.1 version of this mod exists (looked up on Modrinth), so install that instead of the old jar. Not rated and in no percentage."],
     ["engine", "A renderer, performance or patch mod (OptiFine, FastCraft, Embeddium, FoamFix, mixin loaders...) that only made sense on its own Minecraft version. The layer never hosts it; use its modern replacement. Not rated and in no percentage."]].forEach(function (t) {
      var row = el("div", "tier");
      row.appendChild(el("span", "badge " + t[0], LABEL[t[0]]));
      row.appendChild(el("span", null, t[1]));
      tiers.appendChild(row);
    });
    var f = el("div", "tier");
    f.appendChild(el("span", "badge fails", "Fails"));
    var fs = el("span"); fs.appendChild(document.createTextNode("Disabled at load. "));
    fs.appendChild(el("b", null, "Crashes")); fs.appendChild(document.createTextNode(" takes the game down."));
    f.appendChild(fs);
    tiers.appendChild(f);
    d.appendChild(tiers);
    var note = el("p", "note");
    note.appendChild(el("b", null, "Most “Works” entries are simply not tested thoroughly yet"));
    note.appendChild(document.createTextNode(", they are not known to be broken."));
    d.appendChild(note);
    var det = el("details");
    det.appendChild(el("summary", null, "Where a badge comes from"));
    var p = el("p");
    function b(t) { p.appendChild(el("b", null, t)); }
    function t(s) { p.appendChild(document.createTextNode(s)); }
    t("Results are per legacy Minecraft version: the same mod can differ on 1.7.10 and 1.12.2. The status of a player report is the status label of its issue (kept current when a fix is retested); a closed fixed issue counts as working. A mod's badge comes from the highest-ranked source, and the newest result of that source decides: ");
    b("player reports"); t(" (issues labelled "); p.appendChild(el("code", null, "compatibility")); t("; a newer maintainer or in-game result replaces an older report) outrank ");
    b("maintainer"); t(" results, which outrank the "); b("in-game test");
    t(" (a real modpack session or the self test that places every block, uses every item and spawns every mob), which outranks the automated ");
    b("startup test"); t(", which outranks the offline "); b("automated check");
    t(" (translates the jar without starting the game and checks that everything it uses exists). The startup test only checks that a mod loads, so any player report replaces it.");
    det.appendChild(p);
    d.appendChild(det);
    return d;
  }

  // ---------- search view (the landing page) ----------
  var VERSION_STAGE = { "1.7.10": "Beta", "1.12.2": "Beta", "1.6.4": "Beta", "1.5.2": "Alpha", "1.4.7": "Alpha", "1.2.5": "Alpha", "b1.7.3": "Alpha", "1.20.1": "Alpha" };
  var WHO = { community: "Player report", maintainer: "Maintainer", client: "In-game test", corpus: "Startup test", probe: "Automated check" };
  var STATUS_HINT = { perfect: "survival-ready", playable: "most gameplay works", works: "basics work, not tested deeply", partial: "some features broken", loads: "starts cleanly, play test pending", fails: "disabled at startup", crashes: "takes the game down",
                      native: "a native NeoForge 1.21.1 version exists; not rated", engine: "never hosted by design; not rated" };
  function isGood(s) { return s === "perfect" || s === "playable" || s === "works"; }
  function runs(s) { return isGood(s) || s === "partial" || s === "loads"; }

  var SORTS = {
    relevance: null, // with no query: best rating first, then name
    name: function (a, b) { return a.name.localeCompare(b.name) || byVersion(b.mc, a.mc); },
    best: function (a, b) { return rank(a.status) - rank(b.status) || a.name.localeCompare(b.name); },
    worst: function (a, b) { return rank(b.status) - rank(a.status) || a.name.localeCompare(b.name); },
    most: function (a, b) { return b.entries.length - a.entries.length || a.name.localeCompare(b.name); },
    newest: function (a, b) { return (b.newest || "").localeCompare(a.newest || "") || a.name.localeCompare(b.name); }
  };

  function tokens() { return state.q.toLowerCase().split(/\s+/).map(norm).filter(Boolean); }
  // lower is better; -1 = no match
  function score(m, toks, joined) {
    if (!toks.length) return 0;
    for (var i = 0; i < toks.length; i++) if (m.nn.indexOf(toks[i]) < 0) return -1;
    if (m.nn === joined) return 0;
    if (m.nn.indexOf(joined) === 0) return 1;
    var words = " " + m.low.replace(/[^a-z0-9]+/g, " ") + " ";
    var allWords = toks.every(function (t) { return words.indexOf(" " + t) >= 0; });
    return allWords ? 2 : 3;
  }
  // text matches only (no version / status filter), with their relevance
  function textMatches() {
    var toks = tokens(), joined = toks.join(""), out = [];
    state.all.forEach(function (m) { var sc = score(m, toks, joined); if (sc >= 0) out.push({ m: m, sc: sc }); });
    return out;
  }

  function renderSearch() {
    var base = textMatches();
    var inMc = function (x) { return !state.mc || x.m.mc === state.mc; };
    var inSt = function (x) { return state.status === "all" || x.m.status === state.status; };
    var shown = base.filter(function (x) { return inMc(x) && inSt(x); });
    renderVersionCards(base.filter(inSt));
    renderStatusChips(base.filter(inMc));
    versionNote($("vnote-mods"), state.mc);

    var sortFn = SORTS[state.sort], hasText = tokens().length > 0;
    shown.sort(sortFn ? function (a, b) { return sortFn(a.m, b.m); } : function (a, b) { return hasText ? a.sc - b.sc || a.m.name.length - b.m.name.length || a.m.name.localeCompare(b.m.name) || byVersion(b.m.mc, a.m.mc) : rank(a.m.status) - rank(b.m.status) || a.m.name.localeCompare(b.m.name) || byVersion(b.m.mc, a.m.mc); });

    var info = $("rcount");
    var scope = (state.mc ? " on MC " + state.mc : " across all versions") + (state.status !== "all" ? " rated " + LABEL[state.status].toLowerCase() : "");
    info.textContent = shown.length + (shown.length === 1 ? " result" : " results") + (state.q.trim() ? " for “" + state.q.trim() + "”" : "") + scope;
    $("clear").hidden = !(state.q || state.mc || state.status !== "all");

    var list = $("list");
    list.textContent = "";
    if (!shown.length) {
      var e = el("div", "empty card");
      e.appendChild(el("h3", null, state.q.trim() ? "Nothing found for “" + state.q.trim() + "”" : "Nothing matches these filters"));
      if (base.length) {
        var p = el("p", null, base.length + " " + (base.length === 1 ? "result is" : "results are") + " hidden by the version / rating filter. ");
        var b = el("button", "btn alt", "Show all " + base.length);
        b.type = "button";
        b.onclick = function () { state.mc = ""; state.status = "all"; state.modsShown = PAGE_MODS; replaceHash(searchHash()); renderSearch(); };
        p.appendChild(b);
        e.appendChild(p);
      } else {
        e.appendChild(el("p", null, state.all.length ? "No mod of that name has a result yet. Check the spelling, or search for a shorter part of the name." : "No data yet."));
      }
      var rp = el("p"); rp.appendChild(document.createTextNode("Played it anyway? "));
      rp.appendChild(ext(el("a", null, "Report your result"), reportUrl(state.q.trim(), state.mc)));
      rp.appendChild(document.createTextNode(" and it shows up here."));
      e.appendChild(rp);
      list.appendChild(e);
      return;
    }
    var frag = document.createDocumentFragment();
    shown.slice(0, state.modsShown).forEach(function (x) { frag.appendChild(hitNode(x.m)); });
    list.appendChild(frag);
    if (shown.length > state.modsShown) {
      var wrap = el("div", "more");
      var more = el("button", "btn alt", "Show more (" + (shown.length - state.modsShown) + " left of " + shown.length + ")");
      more.type = "button";
      more.onclick = function () { state.modsShown += PAGE_MODS; renderSearch(); };
      wrap.appendChild(more);
      list.appendChild(wrap);
    }
  }

  function hitNode(m) {
    var a = el("a", "hit");
    a.href = modHref(m);
    a.appendChild(el("span", "badge " + m.status, LABEL[m.status]));
    a.appendChild(el("span", "name", m.name));
    a.appendChild(el("span", "mcpill", "MC " + m.mc));
    if (m.awaitingRetest) a.appendChild(el("span", "badge retest", "Fix released, awaiting retest"));
    a.appendChild(el("span", "meta", checkedText(m, true)));
    return a;
  }

  // one card per legacy version: the version filter, with how many results match and how healthy the version is
  function renderVersionCards(facet) {
    var box = $("vcards");
    box.textContent = "";
    var hasQ = !!state.q.trim() || state.status !== "all";
    var byMc = {}, totalByMc = {}, goodByMc = {}, runByMc = {}, statByMc = {};
    var nativeByMc = {}, engineByMc = {};
    state.all.forEach(function (m) {
      if (m.status === "native") { nativeByMc[m.mc] = (nativeByMc[m.mc] || 0) + 1; return; }
      if (m.status === "engine") { engineByMc[m.mc] = (engineByMc[m.mc] || 0) + 1; return; }
      totalByMc[m.mc] = (totalByMc[m.mc] || 0) + 1;
      if (isGood(m.status)) goodByMc[m.mc] = (goodByMc[m.mc] || 0) + 1;
      if (runs(m.status)) runByMc[m.mc] = (runByMc[m.mc] || 0) + 1;
      (statByMc[m.mc] = statByMc[m.mc] || {})[m.status] = ((statByMc[m.mc] || {})[m.status] || 0) + 1;
    });
    // with no search or rating filter the card counts the mods the layer has to handle; a search still counts every match, native and engine mods included
    facet.forEach(function (x) { if (hasQ || counted(x.m.status)) byMc[x.m.mc] = (byMc[x.m.mc] || 0) + 1; });
    Object.keys(nativeByMc).concat(Object.keys(engineByMc)).forEach(function (v) { if (!totalByMc[v]) totalByMc[v] = 0; });
    var versions = SUPPORTED.concat(Object.keys(totalByMc).filter(function (v) { return SUPPORTED.indexOf(v) < 0; }).sort(byVersion).reverse());
    versions = versions.filter(function (v) { return totalByMc[v] || nativeByMc[v] || engineByMc[v]; });
    function card(id, title, stage, count, sub, bar) {
      var b = el("button", "vcard");
      b.type = "button";
      b.setAttribute("aria-pressed", String(state.mc === id));
      var top = el("div", "vtop"); top.appendChild(el("b", null, title));
      if (stage) top.appendChild(el("small", "stage " + stage.toLowerCase(), stage));
      b.appendChild(top);
      var n = el("div", "vnum", String(count)); n.appendChild(el("small", null, hasQ ? (count === 1 ? " match" : " matches") : " mods"));
      b.appendChild(n);
      if (sub) b.appendChild(el("div", "vsub", sub));
      if (bar) b.appendChild(bar);
      b.onclick = function () { state.mc = state.mc === id ? "" : id; state.modsShown = PAGE_MODS; replaceHash(searchHash()); renderSearch(); };
      return b;
    }
    function statBar(counts) {
      var t = 0, bar = el("div", "bar"); bar.setAttribute("aria-hidden", "true");
      ORDER.forEach(function (s) { t += counts[s] || 0; });   // native and engine mods are not part of the bar
      ORDER.forEach(function (s) { var sp = el("span"); sp.style.width = (t ? 100 * (counts[s] || 0) / t : 0) + "%"; sp.style.background = "var(--" + s + ")"; bar.appendChild(sp); });
      return bar;
    }
    var all = {};
    state.all.forEach(function (m) { all[m.status] = (all[m.status] || 0) + 1; });
    var allCount = hasQ ? facet.length : facet.filter(function (x) { return counted(x.m.status); }).length;
    var allBtn = card("", "All versions", "", allCount, "", statBar(all));
    box.appendChild(allBtn);
    versions.forEach(function (v) {
      box.appendChild(card(v, "MC " + v, VERSION_STAGE[v] || "", byMc[v] || 0, (totalByMc[v] ? Math.round(100 * (runByMc[v] || 0) / totalByMc[v]) + "% start and run" : "no rated mods") + (goodByMc[v] ? " · " + goodByMc[v] + " confirmed working" : "") +
        (nativeByMc[v] ? " · " + nativeByMc[v] + " have a native 1.21.1 version" : "") + (engineByMc[v] ? " · " + engineByMc[v] + " engine mods not needed" : ""), statBar(statByMc[v] || {})));
    });
  }

  function renderStatusChips(facet) {
    var box = $("chips");
    box.textContent = "";
    var counts = {};
    facet.forEach(function (x) { counts[x.m.status] = (counts[x.m.status] || 0) + 1; });
    var items = [["all", "All ratings", facet.length]].concat(ORDER.concat(EXTRA).map(function (s) { return [s, LABEL[s], counts[s] || 0]; }));
    items.forEach(function (c) {
      var b = el("button", "chip" + (c[0] !== "all" ? " st " + c[0] : ""));
      b.type = "button";
      if (c[0] !== "all") { var d = el("span", "dot"); d.style.background = "var(--" + c[0] + ")"; b.appendChild(d); b.title = LABEL[c[0]] + ": " + STATUS_HINT[c[0]]; }
      b.appendChild(document.createTextNode(c[1] + " "));
      b.appendChild(el("small", null, String(c[2])));
      b.setAttribute("aria-pressed", String(state.status === c[0]));
      if (!c[2] && c[0] !== "all" && state.status !== c[0]) b.classList.add("zero");
      b.onclick = function () { state.status = state.status === c[0] ? "all" : c[0]; state.modsShown = PAGE_MODS; replaceHash(searchHash()); renderSearch(); };
      box.appendChild(b);
    });
  }

  // Notes that belong to one legacy version: 1.20.1 is experimental and its results mean something different from the older versions'.
  function versionNote(host, mc) {
    if (!host) return;
    host.textContent = "";
    host.hidden = mc !== "1.20.1" && mc !== "b1.7.3" && mc !== "1.2.5";
    if (host.hidden) return;
    function p(parts) {
      var e = el("p");
      parts.forEach(function (x) { e.appendChild(typeof x === "string" ? document.createTextNode(x) : x); });
      return e;
    }
    function code(t) { return el("code", null, t); }
    function b(t) { return el("b", null, t); }
    if (mc === "1.2.5") {
      host.appendChild(p([b("Alpha, on by default (no opt-in needed). "), "Minecraft 1.2.5 (ModLoader and early Forge mods) is hosted through the 1.4.7 layer (the release and nightly jars carry the name table it needs; ", code("versions.minecraft125=false"), " in ", code("config/legacyconnector.properties"), " turns it off); put the jars in ", code("mods/1.2.5/"), ". About a dozen small mods (Obsidian Hilt, BucketCraft, Magic Wands, Backpack, Elemental Creepers and others) registered and drew their content in a real client; six small mods were played in survival, save and reload included."]));
      host.appendChild(p([b("Read “Ready to test” with care here. "), "For 1.2.5 it means the jar translates and every reference resolves, but the references include many game members that exist only as empty placeholders (the layer synthesizes them so the jar links; in the 1.2.5 corpus about 1,400 distinct members, 385 of them used by the mods of the latest run). A mod can therefore link and still do nothing in the places that matter. The automated-check table shows how many placeholders each mod uses; a high number is a warning, and none of these results is a test that the mod works."]));
      return;
    }
    if (mc === "b1.7.3") {
      host.appendChild(p([b("Alpha (server-tested). "), "Beta 1.7.3 ModLoader and Forge 1.0 mods go in ", code("mods/b1.7.3/"), ". The layer was contributed by Zekken01. The results here come from that contributor's headless server tests (the mods translate, load, register their content and run their own callbacks); none was tested in a graphical client yet."]));
      host.appendChild(p([b("Archive audit. "), "An offline scan of a 1,040-file Beta 1.7.3 mod archive (1,222 mod payloads) found 544 payloads that need ModLoader, 74 ModLoaderMP and 42 Forge; 548 payloads replace no base game classes (the easiest to support), 572 replace some, 54 are libraries or resources and 20 bundle API patches. The full summary is in ", code("docs/data/b173-archive-audit-summary.json"), "."]));
      return;
    }
    host.appendChild(p([b("Alpha, on by default. "), "Forge 1.20.1 support is remapped in place onto NeoForge 1.21.1 (there is no old game to emulate) and is on by default (it only does something when a Forge 1.20.1 jar is installed); ", code("experimental.forge1201=false"), " in the Legacy Connector config turns it off. Early alpha: a first set of mods works (Terramity and Another Furniture run), most mods below do not link yet: the Minecraft 1.20.1 to 1.21.1 migration covers the common cases, not all of them."]));
    host.appendChild(p([b("What the automated result means here. "), b("Ready to test"), " means every reference of the translated jar resolves against Minecraft 1.21.1, NeoForge and the other jars of the run, including the layer's Forge facades. It is a link check only. A server start that registers a mod's content is a higher rating (", b("Starts, untested"), " and up, from the in-game test). The check now tells which unresolved references can matter: a jar whose unresolved references all sit in code nothing runs at startup (optional integrations whose mod is not installed, classes no entry point reaches; the layer's stand-ins only throw if that code is used) is rated “Starts and loads” with a note naming the integrations that are off. A jar with an unresolved reference in code that does run is “Does not start” (on this version that means unresolved references, not a measured failed start). Mods with a native NeoForge 1.21.1 version and engine/performance mods are not rated at all and are left out of every percentage."]));
    host.appendChild(p([b("Libraries. "), "Architectury, Curios, Patchouli, GeckoLib, Cloth Config, Resourceful Lib/Config, Puzzles Lib, Citadel, Jade and a few more use the ", b("native NeoForge 1.21.1 build"), " (same mod id): install it in the mods folder and the 1.20.1 jar is skipped (shown as “Use the native 1.21.1 version”, in no percentage). Without the 1.21.1 build the pack's 1.20.1 jar is translated as a fallback; with neither, the log names the build to install. Rewrites exist for Architectury, Curios and Patchouli; GeckoLib content mods are not fully supported yet."]));
  }

  // ---------- one mod ----------
  var BASIS_TEXT = { community: "the newest player reports", maintainer: "the maintainer's own test", client: "an in-game test (a real session or the self test)", corpus: "the automated startup test", probe: "the offline automated check (the game was not started)" };

  function copyText(text, done) {
    function fallback() {
      var t = document.createElement("textarea"); t.value = text; t.style.position = "fixed"; t.style.opacity = "0"; document.body.appendChild(t); t.select();
      try { document.execCommand("copy"); } catch (e) {}
      document.body.removeChild(t); done();
    }
    if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).then(done, fallback); else fallback();
  }

  function renderModPage() {
    var host = $("modpage"), p = state.p;
    host.textContent = "";
    var key = norm(p.name);
    var mine = state.all.filter(function (m) { return m.nn === key; });
    var back = el("a", "back", "← All mods");
    back.href = "#/" + (p.name ? "?q=" + enc(p.name) : "");
    host.appendChild(back);
    if (!mine.length) {
      var e = el("div", "card empty");
      e.appendChild(el("h2", null, "No result for “" + (p.name || "?") + "” yet"));
      var pp = el("p"); pp.appendChild(document.createTextNode("This mod has no entry"));
      pp.appendChild(document.createTextNode(p.mc ? " for MC " + p.mc : ""));
      pp.appendChild(document.createTextNode(". "));
      var s = el("a", null, "Search for similar names"); s.href = "#/?q=" + enc(p.name || ""); pp.appendChild(s);
      pp.appendChild(document.createTextNode(" or "));
      pp.appendChild(ext(el("a", null, "report your result"), reportUrl(p.name, p.mc)));
      pp.appendChild(document.createTextNode("."));
      e.appendChild(pp);
      host.appendChild(e);
      return;
    }
    mine.sort(function (a, b) { return (b.mc === p.mc) - (a.mc === p.mc) || byVersion(b.mc, a.mc); });
    var name = mine[0].name;
    var head = el("div", "mhead");
    head.appendChild(el("h1", null, name));
    var share = el("button", "btn ghost", "Copy link");
    share.type = "button";
    share.onclick = function () { copyText(location.href, function () { share.textContent = "Link copied"; setTimeout(function () { share.textContent = "Copy link"; }, 1800); }); };
    head.appendChild(share);
    host.appendChild(head);
    var sum = el("div", "chips");
    mine.forEach(function (m) {
      var c = el("a", "chip");
      c.href = "#/mod/" + encodeURIComponent(m.mc) + "/" + encodeURIComponent(m.name);
      var d = el("span", "dot"); d.style.background = "var(--" + m.status + ")"; c.appendChild(d);
      c.appendChild(document.createTextNode("MC " + m.mc + ": " + LABEL[m.status]));
      if (m.mc === p.mc) c.setAttribute("aria-current", "true");
      sum.appendChild(c);
    });
    host.appendChild(sum);

    mine.forEach(function (m) {
      var sec = el("section", "card vsec" + (m.mc === p.mc ? " focus" : ""));
      sec.id = "mc-" + m.mc;
      var top = el("div", "vhead");
      top.appendChild(el("h2", null, "Minecraft " + m.mc));
      top.appendChild(el("span", "badge " + m.status, LABEL[m.status]));
      if (VERSION_STAGE[m.mc]) top.appendChild(el("small", "stage " + VERSION_STAGE[m.mc].toLowerCase(), VERSION_STAGE[m.mc]));
      sec.appendChild(top);
      var basis = el("p", "small");
      basis.textContent = STATUS_HINT[m.status] ? "This rating (" + STATUS_HINT[m.status] + ") comes from " + (BASIS_TEXT[m.basis] || "the available results") + "." : "This rating comes from " + (BASIS_TEXT[m.basis] || "the available results") + ".";
      sec.appendChild(basis);
      var fresh = el("p", "small fresh", checkedText(m));
      if (m.awaitingRetest) fresh.appendChild(el("span", "badge retest", "Fix released, awaiting retest"));
      sec.appendChild(fresh);
      if (m.retestPending) sec.appendChild(el("p", "small", "A player report of this mod is marked as awaiting a retest; a newer result above replaced it."));
      if (m.nativeUrl) {
        var nat = el("p", "small native-hint");
        nat.appendChild(document.createTextNode(m.status === "native" ? "Use the native 1.21.1 version: " : "A native NeoForge 1.21.1 version of this mod also exists: "));
        var na = ext(el("a", null, m.nativeUrl.replace(/^https?:\/\//, "")), m.nativeUrl); na.rel = "noopener nofollow"; nat.appendChild(na);
        sec.appendChild(nat);
      } else if (m.status === "native") sec.appendChild(el("p", "small native-hint", "Use the native 1.21.1 version of this mod instead of the old jar."));
      var vn = el("div", "vnote"); versionNote(vn, m.mc); if (!vn.hidden) { var dd = el("details", "inline"); dd.appendChild(el("summary", null, "About MC " + m.mc + " support")); while (vn.firstChild) dd.appendChild(vn.firstChild); sec.appendChild(dd); }
      var seenEntry = {};
      m.entries.forEach(function (en) {
        var dk = [en.source, String(en.version || "").trim(), en.status, String(en.notes || "").replace(/\s+/g, " ").trim().toLowerCase()].join("|");
        if (seenEntry[dk]) return;
        seenEntry[dk] = true;
        var row = el("div", "entry");
        var t = el("div", "top");
        t.appendChild(el("span", "badge " + en.status, LABEL[en.status] || en.status));
        t.appendChild(el("b", null, (WHO[en.source] || "Result") + (en.version ? " · " + en.version : "")));
        if (en.issue) t.appendChild(ext(el("a", null, "Issue #" + en.issue), "https://github.com/" + REPO + "/issues/" + en.issue));
        if (en.date) t.appendChild(el("span", "meta", en.date));
        if (en.lc) t.appendChild(el("span", "meta", "Connector " + en.lc));
        if (en.awaitingRetest) t.appendChild(el("span", "badge retest", "Awaiting retest"));
        if (en.link) { var l = ext(el("a", null, "mod page"), en.link); l.rel = "noopener nofollow"; t.appendChild(l); }
        row.appendChild(t);
        if (en.notes || en.note) row.appendChild(el("p", null, (en.note ? en.note + (en.notes ? ": " : "") : "") + (en.notes || "")));
        if (en.reportedAs && norm(en.reportedAs) !== norm(m.name)) row.appendChild(el("p", "small", "Reported as: " + en.reportedAs));
        sec.appendChild(row);
      });
      var r = ext(el("a", "btn", "Report your result on MC " + m.mc), reportUrl(m.name, m.mc));
      r.style.marginTop = "12px";
      sec.appendChild(r);
      host.appendChild(sec);
    });
    var other = el("p", "small");
    other.appendChild(document.createTextNode("Played it on a version that is not listed here? "));
    other.appendChild(ext(el("a", null, "Report that version"), reportUrl(name, "")));
    other.appendChild(document.createTextNode(". Ratings: see the key below, or "));
    var ab = el("a", null, "how results are rated"); ab.href = "#/about"; other.appendChild(ab);
    other.appendChild(document.createTextNode("."));
    host.appendChild(other);
    host.appendChild(legendNode(false));
  }

  // ---------- automated view ----------
  function renderCompare() {
    var box = $("compare");
    box.textContent = "";
    var mcs = probeVersions();
    if (!mcs.length) { box.appendChild(el("p", "empty", "No probe results published yet.")); return; }
    mcs.forEach(function (mc) {
      var runs = runsOf(mc), r = runs[0], c = r.counts, t = total(c);
      var card = el("div", "cmp");
      card.appendChild(donut(c, { size: 120, R: 56, r: 36, big: 24, label: "MC " + mc + ": " + Math.round(rate(c)) + " percent of applicable mods are ready to test" }));
      card.appendChild(el("h3", null, "Minecraft " + mc));
      var ready = (c.links || 0) + (c.soft || 0);
      var big = el("div", "big", pct(ready, applicable(c)));
      card.appendChild(big);
      var sub = el("div", "sub", ready + " of " + applicable(c) + " applicable mods ready to test · " + t + " checked" + ((c.native || c.engine) ? " (not counted: " + [c.native ? c.native + " native 1.21.1" : "", c.engine ? c.engine + " engine mods" : ""].filter(Boolean).join(", ") + ")" : ""));
      card.appendChild(sub);
      var foot = el("div", "foot");
      foot.appendChild(stackBar(c));
      if (runs[1]) {
        var d = rate(c) - rate(runs[1].counts);
        var dl = el("span", "small");
        var dv = el("span", "delta " + (d > 0.05 ? "up" : d < -0.05 ? "down" : ""), (d > 0 ? "+" : "") + d.toFixed(1) + " pts");
        dl.appendChild(dv); dl.appendChild(document.createTextNode(" since " + runs[1].date));
        foot.appendChild(dl);
      }
      var go = el("button", "btn ghost", "Details");
      go.type = "button";
      go.onclick = function () { selectProbe(mc); document.getElementById("ptabs").scrollIntoView({ behavior: "smooth", block: "start" }); };
      foot.appendChild(go);
      card.appendChild(foot);
      box.appendChild(card);
    });
  }

  function selectProbe(mc) {
    state.pmc = mc; state.run = runsOf(mc)[0]; state.kind = "all"; state.pShown = PAGE_PROBE; state.histAll = false;
    setHash("automated", mc);
    renderAutomated();
    var t = document.querySelector("#ptabs [aria-selected=true]"); if (t && document.activeElement && document.activeElement.closest && document.activeElement.closest("#ptabs")) t.focus();
  }

  function renderRunSelect() {
    var sel = $("run");
    sel.textContent = "";
    renderSourceSwitch();
    var runs = runsOf(state.pmc);
    runs.forEach(function (r, i) {
      var o = el("option", null, (r.version ? "Connector " + r.version + ", " : "") + r.date + ", " + total(r.counts) + " mods" + (i === 0 ? " (latest)" : ""));
      o.value = String(i);
      sel.appendChild(o);
    });
    sel.value = String(Math.max(0, runs.indexOf(state.run)));
    sel.onchange = function () { state.run = runs[+sel.value]; state.kind = "all"; state.pShown = PAGE_PROBE; renderChart(); renderPList(); renderRunInfo(); };
    renderRunInfo();
  }
  var SOURCE_LABEL = { local: "local", modrinth: "Modrinth top downloads", mcarchive: "MCArchive corpus", corpus: "maintainer corpus" };
  function sourceLabel(src) { return SOURCE_LABEL[src] || src; }
  // one button per jar population of this Minecraft version; runs of different sources are never compared with each other
  function renderSourceSwitch() {
    var host = $("srcswitch");
    if (!host) return;
    host.textContent = "";
    var srcs = sourcesOf(state.pmc), cur = sourceFor(state.pmc);
    host.hidden = srcs.length < 2;
    if (srcs.length < 2) return;
    host.appendChild(document.createTextNode("Jar source "));
    srcs.forEach(function (src) {
      var r = runsOfSource(state.pmc, src)[0];
      var b = el("button", "chip", sourceLabel(src) + " (" + total(r.counts) + " mods)");
      b.type = "button";
      b.setAttribute("aria-pressed", src === cur ? "true" : "false");
      b.onclick = function () { state.psrc[state.pmc] = src; state.run = runsOf(state.pmc)[0]; state.kind = "all"; state.pShown = PAGE_PROBE; state.histAll = false; renderAutomated(); };
      host.appendChild(b);
    });
  }
  function renderRunInfo() {
    var host = $("runinfo");
    host.textContent = "";
    var r = state.run;
    if (!r) return;
    host.appendChild(document.createTextNode(total(r.counts) + " mods checked \u00B7 " + sourceLabel(sourceOf(r)) + ", " + r.date + (r.version ? ", Connector " + r.version : "")));
    // what changed since the previous run of this version (probe.py "vs"): fixed and regressed mods, so a release that breaks a mod is visible
    if (r.vs) {
      var fixed = r.vs.fixedCount || 0, bad = r.vs.regressedCount || 0;
      var tip = function (list) { return list.map(function (x) { return x[0]; }).join(", "); };
      var up = el("span", "delta up", " \u25B2 " + fixed + " fixed"); up.title = fixed ? tip(r.vs.fixed) : "nothing changed for the better";
      var down = el("span", "delta down", " \u25BC " + bad + " got worse"); down.title = bad ? tip(r.vs.regressed) : "nothing got worse";
      host.appendChild(document.createTextNode(" \u00B7 since " + (r.vs.version ? "Connector " + r.vs.version + ", " : "") + r.vs.date + ":"));
      host.appendChild(up); host.appendChild(document.createTextNode(","));
      host.appendChild(down);
    }
    // rendering smoke test: references that point at nothing (probe.py "assets")
    if (r.assets && r.assets.checked) {
      var ar = el("div", "small");
      ar.style.marginTop = "4px";
      ar.textContent = "Resource check: " + r.assets.modsWithLayerProblems + " of " + r.assets.checked + " mods lose " + r.assets.layerRefs +
        " model/texture references in translation (possible missing textures); " + r.assets.modsWithOwnProblems + " more have " + r.assets.ownRefs + " that are missing in the mod's own jar too.";
      host.appendChild(ar);
    }
    // the environment the run used, for telling a change of status from a change of tooling
    if (r.env) {
      var bits = [];
      if (r.env.neoforge) bits.push("NeoForge " + r.env.neoforge);
      if (r.env.shim) bits.push("shim " + r.env.shim);
      if (r.env.jars) bits.push(r.env.jars + " jars");
      if (bits.length) { var e = el("div", "small"); e.style.marginTop = "4px"; e.textContent = "Run environment: " + bits.join(" \u00B7 "); host.appendChild(e); }
    }
  }

  function setKind(k) { state.kind = state.kind === k ? "all" : k; state.pShown = PAGE_PROBE; renderChart(); renderPList(); }

  function renderChart() {
    var host = $("chart");
    host.textContent = "";
    var run = state.run;
    if (!run) { host.appendChild(el("p", "empty", "No probe run for this version yet.")); return; }
    var c = run.counts, t = total(c);
    host.appendChild(donut(c, { cls: "pie", size: 250, R: 116, r: 68, big: 34, sub: "ready to test", interactive: setKind, active: state.kind }));
    var box = el("div", "legendbox");
    KINDS.forEach(function (k) {
      var n = c[k.key] || 0;
      if (!n && k.key === "unresolved") return; // only older runs have this unsplit category
      var row = el("button", "row");
      row.type = "button";
      row.setAttribute("aria-pressed", String(state.kind === k.key));
      var dot = el("span", "dot"); dot.style.background = k.color;
      var label = el("span"); label.appendChild(document.createTextNode(k.label));
      label.appendChild(document.createElement("br"));
      label.appendChild(el("small", null, k.hint));
      row.appendChild(dot); row.appendChild(label); row.appendChild(el("b", null, n + " · " + pct(n, t)));
      row.onclick = function () { setKind(k.key); };
      box.appendChild(row);
    });
    host.appendChild(box);
    // native and engine mods are in no slice and no percentage; they stay listed (and filterable) here
    var extra = UNCOUNTED.filter(function (k) { return c[k.key]; });
    if (extra.length) {
      var ub = el("div", "legendbox uncounted");
      ub.appendChild(el("p", "small", "Not counted in the percentages above:"));
      extra.forEach(function (k) {
        var row = el("button", "row");
        row.type = "button";
        row.setAttribute("aria-pressed", String(state.kind === k.key));
        var dot = el("span", "dot"); dot.style.background = k.color;
        var label = el("span"); label.appendChild(document.createTextNode(k.label)); label.appendChild(document.createElement("br")); label.appendChild(el("small", null, k.hint));
        row.appendChild(dot); row.appendChild(label); row.appendChild(el("b", null, String(c[k.key])));
        row.onclick = function () { setKind(k.key); };
        ub.appendChild(row);
      });
      host.appendChild(ub);
    }
  }

  function sparkline(runsAsc) {
    var W = 600, H = 130, L = 34, Rr = 14, T = 12, B = 26;
    var root = svg("svg", { "class": "spark", viewBox: "0 0 " + W + " " + H, role: "img", "aria-label": "Share ready to test per run, " + runsAsc.length + " runs" });
    [0, 50, 100].forEach(function (g) {
      var y = T + (H - T - B) * (1 - g / 100);
      root.appendChild(svg("line", { x1: L, x2: W - Rr, y1: y, y2: y, "class": "grid" }));
      var tx = svg("text", { x: L - 6, y: y + 4, "text-anchor": "end" }); tx.textContent = g + "%"; root.appendChild(tx);
    });
    var pts = runsAsc.map(function (r, i) {
      return [L + (W - L - Rr) * (runsAsc.length > 1 ? i / (runsAsc.length - 1) : 0.5), T + (H - T - B) * (1 - rate(r.counts) / 100), r];
    });
    root.appendChild(svg("polyline", { "class": "line", points: pts.map(function (p) { return p[0].toFixed(1) + "," + p[1].toFixed(1); }).join(" ") }));
    pts.forEach(function (p, i) {
      if (pts.length <= 40 || i === pts.length - 1) {
        var c = svg("circle", { cx: p[0].toFixed(1), cy: p[1].toFixed(1), r: pts.length > 20 ? 2.5 : 4 });
        var ti = svg("title", {}); ti.textContent = p[2].date + ": " + rate(p[2].counts).toFixed(1) + "% ready"; c.appendChild(ti);
        root.appendChild(c);
      }
    });
    [0, pts.length - 1].forEach(function (i, k) {
      if (k && i === 0) return;
      var tx = svg("text", { x: pts[i][0], y: H - 6, "text-anchor": i === 0 && pts.length > 1 ? "start" : "end" });
      tx.textContent = pts[i][2].date; root.appendChild(tx);
    });
    return root;
  }

  function renderTrend() {
    var host = $("trend");
    host.textContent = "";
    var runs = runsOf(state.pmc);
    if (!runs.length) return;
    if (runs.length > 1) host.appendChild(sparkline(runs.slice().reverse()));
    var table = el("table");
    var thead = el("thead"), head = el("tr");
    ["Date", "Connector", "Mods", "Ready", "Placeholder", "Missing", "Not needed", "Ready share", ""].forEach(function (h, i) { head.appendChild(el("th", i >= 2 && i <= 7 ? "num" : "", h)); });
    thead.appendChild(head); table.appendChild(thead);
    var tb = el("tbody");
    (state.histAll ? runs : runs.slice(0, HISTORY_SHOWN)).forEach(function (r) {
      var c = r.counts, t = total(c), tr = el("tr");
      [r.date, r.version || "-", t, (c.links || 0) + (c.soft || 0), c.stubs || 0, missingCount(c), c.obsolete || 0, rate(c).toFixed(1) + "%"].forEach(function (v, i) {
        tr.appendChild(el("td", i >= 2 ? "num" : "", String(v)));
      });
      var td = el("td"); td.appendChild(stackBar(c)); tr.appendChild(td);
      tb.appendChild(tr);
    });
    table.appendChild(tb); stackTable(table);
    var wrap = el("div", "tablewrap"); wrap.appendChild(table);
    host.appendChild(wrap);
    if (runs.length > HISTORY_SHOWN) {
      var more = el("div", "more");
      var b = el("button", "btn alt", state.histAll ? "Show fewer runs" : "Show all " + runs.length + " runs");
      b.type = "button";
      b.onclick = function () { state.histAll = !state.histAll; renderTrend(); };
      more.appendChild(b); host.appendChild(more);
    }
  }

  function renderPList() {
    var host = $("plist");
    host.textContent = "";
    var run = state.run;
    var info = $("filterinfo");
    if (!run) { info.textContent = ""; return; }
    if (!run.mods || !run.mods.length) {
      host.appendChild(el("p", "empty", "The per-mod list of this run was dropped to keep the data small; only the counts are kept."));
      info.textContent = "";
      return;
    }
    var q = state.pq.toLowerCase();
    var rows = run.mods.filter(function (m) {
      return (state.kind === "all" || m[2] === state.kind) && (!q || String(m[0]).toLowerCase().indexOf(q) >= 0);
    });
    if (state.psort === "result") {
      var order = { gap_shim: 0, gap_mod: 1, gap_lib: 2, gap_version: 2, unresolved: 3, stubs: 4, soft: 5, links: 6, obsolete: 7, native: 8, engine: 9 };
      rows = rows.slice().sort(function (a, b) { return (order[a[2]] != null ? order[a[2]] : 7) - (order[b[2]] != null ? order[b[2]] : 7) || String(a[0]).localeCompare(String(b[0])); });
    } else {
      rows = rows.slice().sort(function (a, b) { return String(a[0]).localeCompare(String(b[0])); });
    }
    info.textContent = rows.length + " of " + run.mods.length + (state.kind !== "all" ? " (" + RESLABEL[state.kind] + ")" : "");
    if (!rows.length) { host.appendChild(el("p", "empty", "No mods match.")); return; }
    var table = el("table");
    var thead = el("thead"), head = el("tr");
    [["Mod", ""], ["Version", "col-ver"], ["Result", ""], ["Detail", ""]].forEach(function (h) { head.appendChild(el("th", h[1], h[0])); });
    thead.appendChild(head); table.appendChild(thead);
    var tb = el("tbody");
    rows.slice(0, state.pShown).forEach(function (m) {
      var tr = el("tr");
      tr.appendChild(el("td", "", m[0]));
      tr.appendChild(el("td", "col-ver", m[1]));
      var td = el("td"); td.appendChild(el("span", "res " + m[2], RESLABEL[m[2]] || m[2])); tr.appendChild(td);
      var why = el("td", "why", m[3] || "");
      var sc = run.stubCounts && run.stubCounts[m[0]];
      if (sc && String(m[3] || "").indexOf("synthesized") < 0) {   // 1.2.5: how much of what the mod uses is an empty placeholder
        var stubs = el("div", "small");
        stubs.textContent = "Also uses " + sc + " empty placeholder feature" + (sc === 1 ? "" : "s");
        why.appendChild(stubs);
      }
      // rendering smoke test (m[4] lost in translation, m[5] missing in the mod's own jar too, m[6] examples)
      if (m[4]) {
        var lost = el("div", "small");
        lost.style.color = "var(--unresolved)";
        lost.textContent = m[4] + " model/texture reference(s) missing after translation" + (m[5] ? " (+" + m[5] + " missing in the mod itself)" : "") + (m[6] && m[6][0] ? ": " + String(m[6][0]).replace("[layer] ", "") : "");
        why.appendChild(lost);
      } else if (m[5]) {
        var own = el("div", "small");
        own.textContent = m[5] + " model/texture reference(s) are missing in the mod's own jar too";
        why.appendChild(own);
      }
      tr.appendChild(why);
      tb.appendChild(tr);
    });
    table.appendChild(tb); stackTable(table);
    var wrap = el("div", "tablewrap"); wrap.appendChild(table);
    host.appendChild(wrap);
    if (rows.length > state.pShown) {
      var more = el("div", "more");
      var b = el("button", "btn alt", "Show more (" + (rows.length - state.pShown) + " left of " + rows.length + ")");
      b.type = "button";
      b.onclick = function () { state.pShown += PAGE_PROBE; renderPList(); };
      more.appendChild(b); host.appendChild(more);
    }
  }

  function renderAutomated() {
    renderCompare();
    var has = state.runs.length > 0;
    $("pdetail").hidden = !has;
    if (!has) { $("ptabs").textContent = ""; return; }
    makeTabs($("ptabs"), probeVersions().map(function (mc) { return { id: mc, label: "MC " + mc, count: runsOf(mc).length + (runsOf(mc).length === 1 ? " run" : " runs") }; }), state.pmc, selectProbe, "pdetail");
    versionNote($("vnote-auto"), state.pmc);
    renderRunSelect(); renderChart(); renderTrend(); renderPList();
  }

  // ---------- missing resources ----------
  // data/resources.json: {runs: {<mc>: {version, date, checked, mods: [{name, version, layer, mod, layerItems, modItems}]}}}; an item is
  // [kind (texture|model), where, what, missing reference]. "layer" = lost in translation, "mod" = missing in the mod's own jar too.
  function resVersions() { return Object.keys(state.res).sort(byVersion); }
  function isVanillaRef(ref) { return ref.indexOf(":") < 0 || /^minecraft:/i.test(ref); }

  function renderResources() {
    var versions = resVersions();
    var summary = $("rsummary");
    summary.textContent = "";
    if (!versions.length) {
      $("rtabs").textContent = "";
      summary.appendChild(el("p", "empty", "No resource check results published yet."));
      $("rvanilla").textContent = ""; $("rlist").textContent = ""; $("rinfo").textContent = "";
      return;
    }
    if (!state.res[state.rmc]) state.rmc = versions[0];
    makeTabs($("rtabs"), versions.map(function (mc) { return { id: mc, label: "MC " + mc, count: state.res[mc].mods.length + " mods" }; }), state.rmc,
      function (mc) { state.rmc = mc; state.rShown = 40; setHash("resources", mc); renderResources(); }, "rsummary");
    var run = state.res[state.rmc];
    var lostMods = run.mods.filter(function (m) { return m.layer > 0; });
    var lost = lostMods.reduce(function (a, m) { return a + m.layer; }, 0);
    var own = run.mods.reduce(function (a, m) { return a + m.mod; }, 0);
    var head = el("div", "chart");
    var big = el("div");
    big.appendChild(el("div", "bignum", String(lostMods.length)));
    big.appendChild(el("div", "small", "of " + run.checked + " mods lose " + lost + " model/texture reference" + (lost === 1 ? "" : "s") + " in translation"));
    head.appendChild(big);
    var rest = el("div");
    rest.appendChild(el("p", null, (run.mods.length - lostMods.length) + " more mods have " + own + " reference" + (own === 1 ? "" : "s") + " that are missing in their own jars too (not the layer's doing)."));
    rest.appendChild(el("p", "small", "Checked with Connector " + (run.version || "?") + " on " + (run.date || "?") + ". Up to " + 300 + " lost and 40 own references are listed per mod."));
    head.appendChild(rest);
    summary.appendChild(head);
    renderVanillaGaps(run);
    renderResList(run);
  }

  function renderVanillaGaps(run) {
    var host = $("rvanilla");
    host.textContent = "";
    var byRef = {};
    run.mods.forEach(function (m) {
      (m.layerItems || []).forEach(function (it) {
        if (!isVanillaRef(it[3])) return;
        var key = it[0] + "|" + it[3].replace(/^minecraft:/i, "");
        var e = byRef[key] || (byRef[key] = { kind: it[0], ref: it[3].replace(/^minecraft:/i, ""), mods: {} });
        e.mods[m.name] = true;
      });
    });
    var list = Object.keys(byRef).map(function (k) { return byRef[k]; });
    list.forEach(function (e) { e.n = Object.keys(e.mods).length; });
    list.sort(function (a, b) { return b.n - a.n || a.ref.localeCompare(b.ref); });
    if (!list.length) { host.appendChild(el("p", "empty", "None found in this run.")); return; }
    var table = el("table"), thead = el("thead"), hr = el("tr");
    ["Vanilla file", "Kind", "Mods", "Needed by"].forEach(function (h, i) { hr.appendChild(el("th", i === 2 ? "num" : "", h)); });
    thead.appendChild(hr); table.appendChild(thead);
    var tb = el("tbody");
    list.slice(0, 60).forEach(function (e) {
      var tr = el("tr");
      var c = el("td"); c.appendChild(el("code", null, e.ref)); tr.appendChild(c);
      tr.appendChild(el("td", "", e.kind));
      tr.appendChild(el("td", "num", String(e.n)));
      var names = Object.keys(e.mods).sort();
      tr.appendChild(el("td", "why", names.slice(0, 4).join(", ") + (names.length > 4 ? " +" + (names.length - 4) + " more" : "")));
      tb.appendChild(tr);
    });
    table.appendChild(tb); stackTable(table);
    host.appendChild(table);
    if (list.length > 60) host.appendChild(el("p", "small", "Showing the 60 most needed of " + list.length + "."));
  }

  function renderResList(run) {
    var host = $("rlist");
    host.textContent = "";
    var q = state.rq.toLowerCase();
    var onlyLost = state.rfilter === "layer";
    var rows = run.mods.filter(function (m) {
      if (onlyLost && !m.layer) return false;
      if (!q) return true;
      if (m.name.toLowerCase().indexOf(q) >= 0) return true;
      return (m.layerItems || []).concat(onlyLost ? [] : (m.modItems || [])).some(function (it) { return (it[1] + " " + it[2]).toLowerCase().indexOf(q) >= 0; });
    });
    $("rinfo").textContent = rows.length + " of " + run.mods.length + " mods";
    if (!rows.length) { host.appendChild(el("p", "empty", "No mods match.")); return; }
    rows.slice(0, state.rShown).forEach(function (m) {
      var d = el("details", "mod");
      var s = el("summary");
      s.appendChild(el("span", "name", m.name));
      s.appendChild(el("span", "meta", m.version || ""));
      if (m.layer) s.appendChild(el("span", "res layer", m.layer + " lost"));
      if (m.mod && !onlyLost) s.appendChild(el("span", "res own", m.mod + " own"));
      d.appendChild(s);
      var built = false;
      d.addEventListener("toggle", function () {
        if (!d.open || built) return;
        built = true;
        var body = el("div", "body");
        var items = (m.layerItems || []).map(function (it) { return it.concat(["layer"]); });
        if (!onlyLost) items = items.concat((m.modItems || []).map(function (it) { return it.concat(["own"]); }));
        var table = el("table"), thead = el("thead"), hr = el("tr");
        ["", "Kind", "Where", "What is missing"].forEach(function (h) { hr.appendChild(el("th", "", h)); });
        thead.appendChild(hr); table.appendChild(thead);
        var tb = el("tbody");
        items.forEach(function (it) {
          var tr = el("tr");
          var v = el("td"); v.appendChild(el("span", "res " + it[4], it[4] === "layer" ? "Lost" : "Mod's own")); tr.appendChild(v);
          tr.appendChild(el("td", "", it[0]));
          tr.appendChild(el("td", "why", it[1]));
          var w = el("td", "why"); w.appendChild(document.createTextNode(it[2].replace(/ ?[^ ]*$/, "") + " ")); w.appendChild(el("code", null, it[3])); tr.appendChild(w);
          tb.appendChild(tr);
        });
        table.appendChild(tb); stackTable(table);
        body.appendChild(table);
        if (m.layer > (m.layerItems || []).length) body.appendChild(el("p", "small", "Showing " + (m.layerItems || []).length + " of " + m.layer + " lost references."));
        d.appendChild(body);
      });
      host.appendChild(d);
    });
    if (rows.length > state.rShown) {
      var more = el("div", "more");
      var b = el("button", "btn alt", "Show more (" + (rows.length - state.rShown) + " left of " + rows.length + ")");
      b.type = "button";
      b.onclick = function () { state.rShown += 40; renderResList(run); };
      more.appendChild(b); host.appendChild(more);
    }
  }

  // ---------- boot ----------
  // Scheduled jobs cannot push to the protected master branch: they write the data files to the branch "site-data", which is read
  // first; the copy next to this page (master) is the fallback.
  var DATA_BRANCH = "https://raw.githubusercontent.com/KyleBeep/Legacy-Connector/site-data/docs/";
  function load(path) {
    function local() {
      return fetch(path, { cache: "no-cache" }).then(function (r) { return r.ok ? r.json() : {}; }).catch(function () { return {}; });
    }
    return fetch(DATA_BRANCH + path, { cache: "no-cache" }).then(function (r) { return r.ok ? r.json() : local(); }).catch(local);
  }

  function init() {
    setTheme(document.documentElement.getAttribute("data-theme") || "light", false);
    $("theme").onclick = function () { setTheme(document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark", true); };
    Array.prototype.forEach.call(document.querySelectorAll(".report-link"), function (a) { ext(a, reportUrl("")); });
    $("legend-about").appendChild(legendNode(true));
    $("legend-mods").appendChild(legendNode(false));
    $("q").addEventListener("input", function (e) { state.q = e.target.value; state.modsShown = PAGE_MODS; replaceHash(searchHash()); renderSearch(); });
    $("searchform").addEventListener("submit", function (e) { e.preventDefault(); var f = document.querySelector("#list .hit"); if (f) f.focus(); });
    $("sort").addEventListener("change", function (e) { state.sort = e.target.value; state.modsShown = PAGE_MODS; replaceHash(searchHash()); renderSearch(); });
    $("clear").addEventListener("click", function () { state.q = ""; state.mc = ""; state.status = "all"; state.modsShown = PAGE_MODS; $("q").value = ""; replaceHash(searchHash()); renderSearch(); $("q").focus(); });
    $("pq").addEventListener("input", function (e) { state.pq = e.target.value; state.pShown = PAGE_PROBE; renderPList(); });
    $("psort").addEventListener("change", function (e) { state.psort = e.target.value; renderPList(); });
    $("rq").addEventListener("input", function (e) { state.rq = e.target.value; state.rShown = 40; if (state.res[state.rmc]) renderResList(state.res[state.rmc]); });
    $("rfilter").addEventListener("change", function (e) { state.rfilter = e.target.value; state.rShown = 40; if (state.res[state.rmc]) renderResList(state.res[state.rmc]); });
    document.addEventListener("keydown", function (e) {
      if (e.key !== "/" || e.ctrlKey || e.metaKey || e.altKey) return;
      var t = document.activeElement && document.activeElement.tagName;
      if (t === "INPUT" || t === "TEXTAREA" || t === "SELECT") return;
      e.preventDefault();
      if (state.route !== "search") location.hash = "#/";
      $("q").focus();
    });
    window.addEventListener("hashchange", applyRoute);
    $("list").textContent = "Loading…";
    applyRoute();

    var P = window.LC_PRELOAD;
    if (P) boot([P.mods || {}, P.reports || {}, P.probe || {}, P.resources || {}]);
    else Promise.all([load("data/mods.json"), load("data/reports.json"), load("data/probe.json"), load("data/resources.json")]).then(boot);
  }

  function boot(res) {
    state.all = merge(res[0].mods || [], res[1].reports || []);
    state.all.forEach(function (m) { m.nn = norm(m.name); m.low = m.name.toLowerCase(); });
    state.runs = res[2].runs || [];
    state.res = (res[3] && res[3].runs) || {};
    var want = parseHash();
    var rv = resVersions();
    state.rmc = want.route === "resources" && state.res[want.mc] ? want.mc : rv[0] || "";
    var mcs = probeVersions();
    state.pmc = want.route === "automated" && mcs.indexOf(want.mc) >= 0 ? want.mc : mcs[0] || "";
    state.run = state.pmc ? runsOf(state.pmc)[0] : null;
    var newest = state.runs.reduce(function (a, r) { return r.date > a ? r.date : a; }, "");
    $("updated").textContent = newest ? "Last automated probe run: " + newest : "";
    state.loaded = true;
    renderRoute();
  }

  if (window.LC_TEST) { window.LC_TEST.merge = merge; window.LC_TEST.state = state; } // tools/compat/test_site_merge.js
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", init); else init();
})();
