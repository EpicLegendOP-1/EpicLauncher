#!/usr/bin/env bash
# Amethyst keeps LWJGL as finished jars. After editing jre_lwjgl3glfw/lwjgl-3.4.1/src/main/java/org/lwjgl/sdl or util/shaderc,
# this compiles those classes into the jar that the game loads first.
#   android/lwjgl.sh <folder>
set -euo pipefail
src="$(cd "${1:?usage: lwjgl.sh <folder>}" && pwd)"
jars="$src/app_pojavlauncher/src/main/assets/components/lwjgl3/3.4.1"
out="$(mktemp -d)"; trap 'rm -rf "$out"' EXIT
curl -sSfo "$out/jspecify.jar" "${MAVEN:-https://repo1.maven.org/maven2}/org/jspecify/jspecify/1.0.0/jspecify-1.0.0.jar"
mkdir "$out/classes"
javac --release 8 -nowarn -d "$out/classes" -cp "$jars/lwjgl.jar:$jars/lwjgl-sdl.jar:$jars/lwjgl-shaderc.jar:$jars/lwjgl-3.4.1-merged-modules.jar:$out/jspecify.jar" \
  "$src"/jre_lwjgl3glfw/lwjgl-3.4.1/src/main/java/org/lwjgl/{sdl,util/shaderc}/*.java
python3 -I - "$jars" "$out/classes" <<'PY'
import hashlib, pathlib, sys, zipfile
jars, classes = map(pathlib.Path, sys.argv[1:])
target = jars / 'lwjgl-3.4.1-merged-modules.jar'
new = {str(f.relative_to(classes)): f.read_bytes() for f in sorted(classes.rglob('*.class'))}
with zipfile.ZipFile(target) as old:
    kept = [(i, old.read(i)) for i in old.infolist() if i.filename not in new]
with zipfile.ZipFile(target, 'w', zipfile.ZIP_DEFLATED) as jar:
    for info, data in kept: jar.writestr(info, data, zipfile.ZIP_DEFLATED)
    for name, data in new.items(): jar.writestr(zipfile.ZipInfo(name), data, zipfile.ZIP_DEFLATED)
# The app unpacks the jars again when this changes
(jars / 'version').write_text(hashlib.sha1(b''.join(f.read_bytes() for f in sorted(jars.glob('*.jar')))).hexdigest())
PY
echo "Updated $jars"
