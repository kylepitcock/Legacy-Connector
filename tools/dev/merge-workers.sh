#!/bin/bash
# Merges the commits of worker branches into master behind the gate: the branches are merged into a scratch branch made from master,
# tools/dev/gate.sh runs there, and only when it passes is master fast-forwarded (and pushed with --push). A branch that does not merge
# cleanly is skipped and named. Meant for the lead of parallel issue-worker agents (merge what is committed, e.g. before usage runs out).
#   usage: tools/dev/merge-workers.sh [--push] <branch>...
# The LAST line is `merge-workers: ok <sha>`, `merge-workers: nothing new` or `merge-workers: FAILED (...)`.
cd "$(dirname "$0")/../.." || exit 1
push=0; [ "$1" = "--push" ] && { push=1; shift; }
[ $# -eq 0 ] && { echo "usage: $0 [--push] <branch>..."; exit 2; }
[ "$(git branch --show-current)" = master ] || { echo "merge-workers: FAILED (not on master)"; exit 1; }
start=$(git rev-parse HEAD)
scratch="merge-workers-$$"
git checkout -q -b "$scratch" || { echo "merge-workers: FAILED (scratch branch)"; exit 1; }
merged=()
for b in "$@"; do
  if [ -z "$(git log --oneline HEAD.."$b" 2>/dev/null)" ]; then continue; fi
  if git merge --no-edit -q -m "Merge branch '$b'" "$b" >/dev/null 2>&1; then merged+=("$b"); echo "merged $b ($(git log --oneline "$start".."$b" | wc -l | tr -d ' ') commits)"
  else git merge --abort; echo "skipped $b (conflict)"; fi
done
finish() { git checkout -q master; git branch -q -D "$scratch"; }
if [ ${#merged[@]} -eq 0 ]; then finish; echo "merge-workers: nothing new"; exit 0; fi
bash tools/dev/gate.sh > build/devtools/merge-workers-gate.txt 2>&1
tail -3 build/devtools/merge-workers-gate.txt
if ! tail -1 build/devtools/merge-workers-gate.txt | grep -q "gate: ok"; then finish; echo "merge-workers: FAILED (gate; master unchanged)"; exit 1; fi
sha=$(git rev-parse HEAD)
git checkout -q master && git merge -q --ff-only "$sha" && git branch -q -D "$scratch"
[ $push -eq 1 ] && { git push -q origin master || { echo "merge-workers: FAILED (push)"; exit 1; }; }
echo "merge-workers: ok $(git rev-parse --short HEAD)"
