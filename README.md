# Epic Launcher

A Minecraft: Java Edition launcher for Windows with instances and Modrinth mods.

## Download
Get the latest `Epic-Launcher-*-portable.exe` from the [Releases page](../../releases/latest). There's nothing to install: double-click it to run.
If Windows shows "Windows protected your PC", click **More info**, then **Run anyway** (the app isn't code-signed).

## Features
- Create instances: Vanilla, Fabric or Quilt, any Minecraft version. The right Java downloads automatically.
- Browse Modrinth for mods, modpacks, resource packs and shaders. Required dependencies install automatically.
- Add your own `.jar` mods with "Add files" or by drag and drop. Turn mods on or off, delete them, check for updates and update everything at once.
- Import `.mrpack` modpacks.
- Microsoft account sign in, plus offline accounts once a Microsoft account is added.
- Live game logs, plus per-instance RAM, Java and window settings.

## Build from source
```
npm install
npm start                                  # run in development
npx electron-builder --win portable zip    # build the Windows .exe
```

Not affiliated with Mojang or Microsoft.
