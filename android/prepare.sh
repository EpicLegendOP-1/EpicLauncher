#!/usr/bin/env bash
# Puts the Epic Client source together: Zalith Launcher 2 at the pinned commit plus the changes in this folder.
#   android/prepare.sh <empty folder>
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
out="${1:?usage: prepare.sh <folder>}"
source "$here/upstream.env"

mkdir -p "$out"
out="$(cd "$out" && pwd)"
if [ -n "$(ls -A "$out")" ]; then echo "$out is not empty" >&2; exit 1; fi

git -C "$out" init -q
git -C "$out" fetch -q --depth 1 "$UPSTREAM" "$COMMIT"
git -C "$out" -c advice.detachedHead=false checkout -q FETCH_HEAD

git -C "$out" rm -rq --pathspec-from-file="$here/removed.txt"
git -C "$out" apply --whitespace=nowarn "$here/epic.patch"
cp -R "$here/overlay/." "$out/"

mods="$out/ZalithLauncher/src/main/assets/epic/mods"
mkdir -p "$mods"
cp "$here"/../src/main/mod-jars/*.jar "$mods/"
chmod +x "$out/gradlew"
echo "Source ready in $out"
