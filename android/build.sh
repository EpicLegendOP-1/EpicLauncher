#!/usr/bin/env bash
# Builds the .apk into dist/. Needs JDK 21 and the Android SDK (ANDROID_HOME).
#   android/build.sh [arm64|x86_64|arm|x86]
# EPIC_KEYSTORE and EPIC_KEYSTORE_PASSWORD sign it with the Epic Client key. Without them it gets a public test key.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/.." && pwd)"
arch="${1:-arm64}"
work="${EPIC_ANDROID_WORK:-$root/dist/android-src}"
export EPIC_VERSION="${EPIC_VERSION:-$(node -p "require('$root/package.json').version")}"

[ -d "$work/ZalithLauncher" ] || "$here/prepare.sh" "$work"
cd "$work"
./gradlew ZalithLauncher:assembleRelease "-Darch=$arch"

suffix=""
[ "$arch" = arm64 ] || suffix="-$arch"
mkdir -p "$root/dist"
cp ZalithLauncher/build/outputs/apk/release/*.apk "$root/dist/Epic-Client-$EPIC_VERSION$suffix.apk"
ls -l "$root"/dist/*.apk
