# Epic Client for Android

An unofficial modified version of [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2) (Copyright (C) 2025-2026 MovTery and contributors), under the GNU GPL version 3, see [LICENSE](LICENSE). It isn't made or supported by the Zalith Launcher developers, so please don't send them bug reports about it.

This folder holds only what Epic Client changes, because the original source is over 500 MB:

- `upstream.env`: the exact Zalith Launcher 2 commit it starts from
- `removed.txt`: files taken out (music player, VPN multiplayer, three old renderers, the packed Java copies)
- `epic.patch`: changes to existing files
- `overlay/`: new files. The Epic Client code is in `overlay/ZalithLauncher/src/main/java/com/epicstudios/epicclient`

The in-game mods come from `src/main/mod-jars`, the same files the PC app uses.

```sh
android/build.sh            # dist/Epic-Client-<version>.apk for 64-bit ARM phones
android/build.sh x86_64     # the same for an emulator
```

To change something: `android/prepare.sh /some/folder`, edit it there, then `android/export.sh /some/folder` saves the changes back here.

Java is downloaded by the app when a Minecraft version needs it, and checked against `overlay/ZalithLauncher/src/main/assets/epic/runtimes.json`.
