#!/usr/bin/env bash
# Builds MobileGlues, the layer that turns Minecraft's OpenGL into what phones have, with mobileglues.patch on top,
# and puts it into Amethyst's folder. Amethyst comes with an older one, which draws 26.3 and newer all black.
#   android/mobileglues.sh <folder>
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
aar="$(cd "${1:?usage: mobileglues.sh <folder>}" && pwd)/app_pojavlauncher/libs/MobileGlues-release.aar"
COMMIT=e341beb # 2.0.1
sdk="${ANDROID_HOME:?}"; ndk="$sdk/ndk/27.3.13750724"; cmake="$sdk/cmake/3.22.1/bin"
work="$(mktemp -d)"; trap 'rm -rf "$work"' EXIT
git clone -q https://github.com/MobileGL-Dev/MobileGlues "$work/src"
cd "$work/src"
git checkout -q "$COMMIT"
git submodule update -q --init --depth 1 MobileGlues-cpp/3rdparty/{xxhash,glslang,SPIRV-Cross} MobileGlues-cpp/include/ska
git apply "$here/mobileglues.patch"
mkdir "$work/aar"; cd "$work/aar"; unzip -q "$aar"
for abi in arm64-v8a armeabi-v7a x86 x86_64; do
  "$cmake/cmake" -S "$work/src/MobileGlues-cpp" -B "$work/$abi" -G Ninja -DCMAKE_MAKE_PROGRAM="$cmake/ninja" \
    -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-21 \
    -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=RelWithDebInfo > /dev/null
  "$cmake/ninja" -C "$work/$abi" mobileglues > /dev/null
  "$ndk"/toolchains/llvm/prebuilt/*/bin/llvm-strip --strip-unneeded "$work/$abi/libmobileglues.so" -o "jni/$abi/libmobileglues.so"
done
rm "$aar"; zip -qr "$aar" .
echo "Updated $aar"
