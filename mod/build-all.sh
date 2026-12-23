#!/usr/bin/env bash
# Builds the mod for every target and copies the jars to ../src/main/mod-jars/ (bundled with the launcher).
#  - targets/*.properties: Fabric builds, 1.14 - 26.x. Needs JDK 25 to run Gradle (Loom 1.20).
#  - legacy/targets/*.properties: Legacy Fabric builds, 1.8.9 - 1.12.2. Gradle 8.14 there can't run on
#    JDK 25, so set LEGACY_JAVA_HOME to a JDK 21 (defaults to JAVA_HOME).
# The launcher picks a jar by the "minecraft" range in its fabric.mod.json (src/main/ingame.js).
set -euo pipefail
cd "$(dirname "$0")"
out=../src/main/mod-jars
mkdir -p "$out"
rm -f "$out"/epiclauncher-mod-*.jar
# older builds may still be in the build folders, so the version is part of the name
version=$(sed -n "s/^mod_version=//p" gradle.properties)
legacy_version=$(sed -n "s/^mod_version=//p" legacy/gradle.properties)
for f in targets/*.properties; do
  t=$(basename "$f" .properties)
  echo "== building for Minecraft $t (Fabric)"
  ./gradlew build --no-daemon -q -Ptarget="$t"
  cp "build/$t/libs/epiclauncher-mod-$version+mc$t.jar" "$out/"
done
for f in legacy/targets/*.properties; do
  t=$(basename "$f" .properties)
  echo "== building for Minecraft $t (Legacy Fabric)"
  (cd legacy && JAVA_HOME="${LEGACY_JAVA_HOME:-${JAVA_HOME:-}}" ./gradlew build --no-daemon -q -Ptarget="$t")
  cp "legacy/build/$t/libs/epiclauncher-mod-$legacy_version+mc$t.jar" "$out/"
done
ls -la "$out"
