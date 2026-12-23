#!/usr/bin/env bash
# Builds the .apk into dist/. Needs JDK 21 and the Android SDK (ANDROID_HOME).
#   android/build.sh [arm64|x86_64] [release|debug]
# EPIC_KEYSTORE and EPIC_KEYSTORE_PASSWORD sign it with the Epic Client key. Without them it gets a public test key.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/.." && pwd)"
arch="${1:-arm64}"
abi="${arch/#arm64/arm64-v8a}"
type="${2:-release}"
work="${EPIC_ANDROID_WORK:-$root/dist/android-src}"
export EPIC_VERSION="${EPIC_VERSION:-$(node -p "require('$root/package.json').version")}"

[ -d "$work/app_pojavlauncher" ] || "$here/prepare.sh" "$work"
cd "$work"
./gradlew ":app_pojavlauncher:assemble${type^}" "-Parch=$abi"

suffix=""
[ "$arch" = arm64 ] || suffix="-$arch"
[ "$type" = release ] || suffix="$suffix-$type"
mkdir -p "$root/dist"
cp app_pojavlauncher/build/outputs/apk/"$type"/*.apk "$root/dist/Epic-Client-$EPIC_VERSION$suffix.apk"
ls -l "$root"/dist/*.apk
