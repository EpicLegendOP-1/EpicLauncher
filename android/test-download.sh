#!/usr/bin/env bash
# Tests how the app downloads over a bad connection. Needs only a JDK.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac -d "$out" "$here/overlay/app_pojavlauncher/src/main/java/com/epicstudios/epicclient/EpicDownload.java" "$here/test/com/epicstudios/epicclient/EpicDownloadTest.java"
java -cp "$out" com.epicstudios.epicclient.EpicDownloadTest
