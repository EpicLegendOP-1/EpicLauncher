#!/usr/bin/env bash
# Turns the releases of versions before OLDEST_PUBLIC into drafts: only people with write access to the
# repository can see or download them, and publishing the draft brings one back. Run by the release
# workflow after a new version is out. Releases without a v<number> tag (android-runtimes-1) are left alone.
set -euo pipefail
: "${GITHUB_REPOSITORY:?}" "${OLDEST_PUBLIC:?}"

older() { [ "$1" != "$2" ] && [ "$(printf '%s\n%s\n' "$1" "$2" | sort -V | head -n1)" = "$1" ]; }

# never leave players without a download
latest=$(gh api "repos/$GITHUB_REPOSITORY/releases/latest" --jq .tag_name)
if older "${latest#v}" "$OLDEST_PUBLIC"; then
  echo "The latest release is $latest, older than $OLDEST_PUBLIC. Nothing hidden."
  exit 0
fi

# read the whole list first, because hiding a release while paging could shift the pages
list=$(gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" --jq '.[] | select(.draft | not) | "\(.id) \(.tag_name)"')
while read -r id tag; do
  [[ "$tag" =~ ^v[0-9]+(\.[0-9]+)*$ ]] || continue
  older "${tag#v}" "$OLDEST_PUBLIC" || continue
  gh api -X PATCH "repos/$GITHUB_REPOSITORY/releases/$id" -F draft=true --silent
  echo "Hidden: $tag"
done <<< "$list"
