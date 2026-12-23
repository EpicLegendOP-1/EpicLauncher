#!/usr/bin/env bash
# The other way around: after editing a folder made by prepare.sh, saves the changes back here.
#   android/export.sh <folder>
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$(cd "${1:?usage: export.sh <folder>}" && pwd)"
source "$here/upstream.env"
cd "$src"

git add -A -- . ':!app_pojavlauncher/src/main/assets/epic/mods'
rm -rf "$here/overlay" "$here/epic.patch" "$here/removed.txt"
git diff --cached --no-renames --diff-filter=D --name-only "$COMMIT" > "$here/removed.txt"

# Binary files can't go in a readable patch, so changed ones are kept whole next to the new files
binary() { git diff --cached --no-renames --diff-filter=M --numstat "$COMMIT" | awk -F'\t' '$1 == "-" { print $3 }'; }
exclude=()
while read -r file; do exclude+=(":!$file"); done < <(binary)
git diff --cached --no-renames --diff-filter=M "$COMMIT" -- . "${exclude[@]}" > "$here/epic.patch"
{ binary; git diff --cached --no-renames --diff-filter=A --name-only "$COMMIT"; } | while read -r file; do
  mkdir -p "$here/overlay/$(dirname "$file")"
  cp "$file" "$here/overlay/$file"
done
echo "Saved $(wc -l < "$here/removed.txt") removed, $(grep -c '^diff --git' "$here/epic.patch") changed and $(find "$here/overlay" -type f | wc -l) new files"
