# Epic Client for Android

Epic Client for phones, made by Epic Studios. It is a modified version of [Amethyst for Android](https://github.com/AngelAuraMC/Amethyst-Android), which is based on [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher), and like them it is under the GNU LGPL version 3: see [LICENSE](LICENSE). The app lists everything it is made of under Settings, GitHub.

This folder holds only what Epic Client changes:

- `upstream.env`: the exact Amethyst commit it starts from
- `removed.txt`: files taken out
- `epic.patch`: changes to existing files
- `overlay/`: new files. The Epic Client code is in `overlay/app_pojavlauncher/src/main/java/com/epicstudios/epicclient`. `overlay/deps` holds six small libraries that Amethyst gets from jitpack.io, each with its own license; `overlay/deps/build.gradle` builds them

The in-game mods come from `src/main/mod-jars`, the same files the PC app uses.

```sh
android/build.sh                 # dist/Epic-Client-<version>.apk for 64-bit ARM phones
android/build.sh x86_64 debug    # for an emulator
```

It needs JDK 21 and the Android SDK with `ndk;27.3.13750724`, `cmake;3.22.1`, `platforms;android-37.2`, `platforms;android-37.0` and `build-tools;36.0.0`.

`android/test-download.sh` tests how the app downloads over a bad connection. It needs only a JDK.

To change something: `android/prepare.sh /some/folder`, edit it there, then `android/export.sh /some/folder` saves the changes back here.

Minecraft 26.3 and newer open more than one window, which Android can't, so `overlay/jre_lwjgl3glfw` shares one between them. It also has the other changes to LWJGL that 26.3 and 26.4 need. `android/lwjgl.sh /some/folder` compiles that into Amethyst's finished LWJGL jar.

The graphics layer is a newer [MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) (LGPL 2.1) than Amethyst's, with `mobileglues.patch` on top. `android/mobileglues.sh /some/folder` builds it. 26.3 and newer need it.

Debug builds can make and start an instance from a computer: `adb shell am start -n com.epicstudios.epicclient/.EpicActivity -e epic_test 1.8.9` (needs `adb root`).

Java is downloaded by the app when a Minecraft version needs it, and checked against `overlay/app_pojavlauncher/src/main/assets/epic/runtimes.json`.
