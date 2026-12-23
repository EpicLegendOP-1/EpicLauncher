#!/usr/bin/env bash
# Copies the Java files from overlay/.../runtimes.json into the release that its "mirror" address points to.
# Runs in the release workflow and does nothing when that release exists.
set -euo pipefail
cd "$(dirname "$0")"
list=overlay/ZalithLauncher/src/main/assets/epic/runtimes.json
tag="$(basename "$(jq -r .mirror "$list")")"
if gh release view "$tag" > /dev/null 2>&1; then echo "$tag is already there"; exit 0; fi

dir="$(mktemp -d)"
source="$(jq -r .source "$list")"
jq -r '.runtimes | to_entries[] | .key as $v | .value.files | to_entries[] | "\($v) \(.key) \(.value.sha256)"' "$list" |
while read -r version file sum; do
  curl -fsSL --retry 3 -o "$dir/jre-$version-$file" "$source/jre-$version/$file"
  echo "$sum  $dir/jre-$version-$file" | sha256sum -c -
done
# A pre-release never counts as the latest version, so the launcher's updater ignores it
gh release create "$tag" --prerelease --title "Java for Epic Client on Android" \
  --notes "Files the phone app downloads by itself. You don't need them." "$dir"/*
