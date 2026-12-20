#!/usr/bin/env bash
# Builds the mod for every target in targets/ and copies the jars to ../src/main/mod-jars/
# (bundled with the launcher). Needs JDK 25 (26.x targets) and JDK 21+ for Gradle.
set -euo pipefail
cd "$(dirname "$0")"
out=../src/main/mod-jars
mkdir -p "$out"
rm -f "$out"/epiclauncher-mod-*.jar
for f in targets/*.properties; do
  t=$(basename "$f" .properties)
  echo "== building for Minecraft $t"
  ./gradlew build --no-daemon -q -Ptarget="$t"
  cp "build/$t/libs/epiclauncher-mod-"*"+mc$t.jar" "$out/"
done
ls -la "$out"
