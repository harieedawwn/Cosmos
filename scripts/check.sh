#!/usr/bin/env bash
# The one definition of "this repo works". Used by agents, the Stop hook and CI. Steps run side by side.
# `--full` for everything. Skips instantly when the code is identical to the last passing run (docs and .md changes don't count). --force reruns.
set -uo pipefail
cd "$(git rev-parse --show-toplevel)" || exit 2

# name|command   (install.py fills these in; keep the whole run under about 2 minutes, leave slower suites to CI)
STEPS=(
  "build-unit|./gradlew -q assembleDebug testDebugUnitTest :core:model:test"
)

# Default: build the app, run the unit tests of the modules changed since origin/main (committed or not) and compile the tests of
# all others. --full runs everything (about 10 minutes on the user's PC); a change to the build itself is always full.
changed_tasks() {
  local base f d all=0; base=$(git merge-base HEAD origin/main 2>/dev/null) || return 1
  { git diff --name-only "$base"; git ls-files --others --exclude-standard; } | sort -u | while read -r f; do
    case "$f" in
      docs/*|reference/*|scripts/*|tools/*|.claude/*|*.md) continue ;;
      build-logic/*|gradle/*|gradlew*|*.gradle.kts|gradle.properties) echo FULL; continue ;;
    esac
    d=$(dirname "$f"); while [ "$d" != . ] && [ ! -f "$d/build.gradle.kts" ]; do d=$(dirname "$d"); done
    [ "$d" = . ] && continue
    [ "$d" = benchmark ] && { echo ":benchmark:assemble"; continue; }
    if grep -q 'jvm.library' "$d/build.gradle.kts"; then echo ":${d//\//:}:test"; else echo ":${d//\//:}:testDebugUnitTest"; fi
  done | sort -u
}
FULL=0; [ "${1:-}" = --full ] && { FULL=1; shift; }
if [ "$FULL" = 0 ] && [ "${1:-}" != --fingerprint ]; then
  tasks=$(changed_tasks | tr '\n' ' ')
  case " $tasks" in *" FULL "*) ;; *) STEPS=("changed|./gradlew -q assembleDebug compileDebugUnitTestKotlin $tasks"); echo "check: ${tasks:-build only}" ;; esac
fi

fingerprint() {  # content hash of code files, the same before and after a commit
  local d idx; d=$(mktemp -d); idx=$d/index; cp "$(git rev-parse --git-dir)/index" "$idx" 2>/dev/null
  GIT_INDEX_FILE=$idx git add -A 2>/dev/null || { echo "unknown-$RANDOM$RANDOM"; rm -rf "$d"; return; }   # never a false "passed"
  GIT_INDEX_FILE=$idx git ls-files -s | grep -vE $'\t(docs/|.*\\.md$)' | sha256sum | cut -d' ' -f1
  rm -rf "$d"
}
mark="$(git rev-parse --absolute-git-dir)/check.ok"
now=$(fingerprint)
case "${1:-}" in
  --fingerprint) echo "$now"; exit 0 ;;
  --force) ;;
  *) [ -f "$mark" ] && [ "$(cat "$mark")" = "$now" ] && { echo "check: already passed on this code"; exit 0; } ;;
esac
[ -f package-lock.json ] && [ ! -d node_modules ] && { npm ci --no-audit --no-fund --loglevel=error || exit 1; }

dir=$(mktemp -d); pids=(); names=()
for s in "${STEPS[@]}"; do
  n=${s%%|*}; names+=("$n")
  ( t=$SECONDS; timeout --kill-after=5 "${CHECK_TIMEOUT:-900}" bash -c "${s#*|}" >"$dir/$n.log" 2>&1 </dev/null; c=$?; echo $((SECONDS - t)) >"$dir/$n.s"; exit $c ) & pids+=($!)
done
fail=0
for i in "${!pids[@]}"; do
  n=${names[$i]}
  if wait "${pids[$i]}"; then echo "ok   $n ($(cat "$dir/$n.s")s)"
  else fail=1; echo "FAIL $n ($(cat "$dir/$n.s" 2>/dev/null)s) log: $dir/$n.log"; tail -n 25 "$dir/$n.log" | cut -c1-240; fi
done
[ $fail -eq 0 ] && fingerprint >"$mark"
exit $fail
