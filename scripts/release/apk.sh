#!/usr/bin/env bash
# Makes the APK the user installs himself: C:/dev/apk/Cosmos-<version>.apk (the `daily` build).
# A number is handed over once. Its heading in docs/WHATSNEW.md then gets the date; with a date there,
# or the file made already, version.txt goes up by 0.0.1 first. Commit both files afterwards.
#   scripts/release/apk.sh [folder]
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
to=${1:-C:/dev/apk}; mkdir -p "$to"
version=$(tr -d '[:space:]' <version.txt)
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "version.txt: $version"; exit 1; }
handed() { [ -e "$to/Cosmos-$version.apk" ] || grep -qF "## $version · " docs/WHATSNEW.md; }
while handed; do
  IFS=. read -r major minor patch <<<"$version"
  patch=$((patch + 1))
  # The build takes two digits a part: after 0.1.99 comes 0.2.0.
  [ "$patch" -le 99 ] || { patch=0; minor=$((minor + 1)); }
  version=$major.$minor.$patch
done
printf '%s\n' "$version" >version.txt
news=$(tr -d '\r' <docs/WHATSNEW.md | awk -v v="$version" '/^## /{on = ($2 == v)} on && /^- /')
[ -n "$news" ] || { echo "docs/WHATSNEW.md has nothing under \"## $version\": write it, then run this again"; exit 1; }

./gradlew -q :app:assembleDaily --max-workers=2
apk=app/build/outputs/apk/daily/app-daily.apk
aapt=$(ls -d "${ANDROID_HOME:?set ANDROID_HOME}"/build-tools/*/ | sort -V | tail -1)aapt2
inside=$("$aapt" dump badging "$apk" | sed -n "s/^package:.* versionName='\([^']*\)'.*/\1/p")
[ "$inside" = "$version" ] || { echo "the APK says $inside, version.txt says $version"; exit 1; }
# Beside its place first, so a copy cut short never has the name of a whole one.
cp "$apk" "$to/.part"; mv "$to/.part" "$to/Cosmos-$version.apk"
sed -i -E "s/^## ${version//./\\.}[[:space:]]*$/## $version · $(date +%F)/" docs/WHATSNEW.md

echo "$to/Cosmos-$version.apk ($(($(stat -c %s "$apk") / 1000)) kB)"
echo "$news"
