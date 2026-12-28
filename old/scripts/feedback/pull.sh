#!/usr/bin/env bash
# Fetches the notes testers made inside Cosmos (Góp ý) and the ones it made after a crash or a
# freeze. Each new one is copied to app/build/feedback/<id>/ and gets a line in docs/INBOX.md.
# Reads the user's Cosmos and Cosmos Test, installs nothing; run it as often as you like.
#
#   scripts/feedback/pull.sh
#   scripts/feedback/pull.sh --from DIR [--inbox FILE] [--to DIR]    (notes in a folder, no phone)
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
export MSYS_NO_PATHCONV=1   # Git Bash would turn /sdcard into a Windows path
REMOTE=/sdcard/Android/data
APPS="app.cosmos.editor app.cosmos.editor.test"
from=""; inbox=docs/INBOX.md; to=app/build/feedback
while [ $# -gt 1 ]; do case "$1" in
  --from) from=$2; shift 2 ;;
  --inbox) inbox=$2; shift 2 ;;
  --to) to=$2; shift 2 ;;
  *) break ;;
esac; done
[ $# -eq 0 ] || { echo "usage: scripts/feedback/pull.sh [--from DIR] [--inbox FILE] [--to DIR]"; exit 2; }

if [ -n "$from" ]; then
  [ -d "$from" ] || { echo "no folder $from"; exit 1; }
  list() { (cd "$from" && for d in */; do [ -e "$d/note.json" ] && [ ! -e "$d/pulled" ] && echo "${d%/}"; done; true); }
  fetch() { cp -r "$from/$1" "$2"; }
  mark() { touch "$from/$1/pulled"; }
else
  adb="${ANDROID_HOME:?set ANDROID_HOME}/platform-tools/adb"
  [ "$("$adb" get-state 2>/dev/null)" = device ] || { echo "no phone connected"; exit 1; }
  # A note still being written has no note.json yet.
  list() { "$adb" shell "for a in $APPS; do cd $REMOTE/\$a/files/feedback 2>/dev/null || continue; for d in *; do [ -e \"\$d/note.json\" ] && [ ! -e \"\$d/pulled\" ] && echo \"\$a/files/feedback/\$d\"; done; done; true" </dev/null | tr -d '\r'; }
  fetch() { "$adb" pull "$REMOTE/$1" "$2" </dev/null >/dev/null; }
  mark() { "$adb" shell "touch $REMOTE/$1/pulled" </dev/null; }
fi

mkdir -p "$to"
new=0
notes=$(list)
for note in $notes; do
  id=${note##*/}
  # The names come from a phone: only the ones Cosmos gives are used as paths.
  [[ $note =~ ^([a-z./]+/)?[0-9]{8}-[0-9]{6}-[0-9a-f]{4}$ && $note != *..* ]] || { echo "skipped $id"; continue; }
  if [ ! -d "$to/$id" ]; then
    # Whole or not at all, so a cable pulled out leaves nothing that looks fetched.
    rm -rf "$to/.half"; mkdir "$to/.half"
    fetch "$note" "$to/.half/$id"
    mv "$to/.half/$id" "$to/$id"; rmdir "$to/.half"
  fi
  if ! grep -qF "$id" "$inbox"; then
    [ -z "$(tail -c 1 "$inbox")" ] || echo >>"$inbox"
    head -n 1 "$to/$id/line.txt" >>"$inbox"
    head -n 1 "$to/$id/line.txt"
    new=$((new + 1))
  fi
  mark "$note"
done
echo "$new new, in $inbox and $to"
