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
- Launch control panel that shows every step of starting the game, with live logs. You can minimize it, close it, and reopen it from the status pill.
- Skin selector with a 3D preview and walk, run and fly animations. Save skins, upload one to your account, and switch capes.
- Worlds and Screenshots tabs for every instance.
- Themes (Dark, Light, OLED, Midnight), accent colors, fonts, animations, and click and hover sounds.
- Auto-updates from GitHub Releases. Your instances are kept when you update.

## Build from source
```
npm install
npm start                                  # run in development
npx electron-builder --win portable zip    # build the Windows .exe
```

Not affiliated with Mojang or Microsoft.

## Epic Admin Panel (owner only)

`admin-panel/` is a separate Windows app for the Epic Studios owner: who is online, what they are playing, every player's instances and mods.
It has its own local owner login (username, password and two security questions), checked by the server (`api/launcher/` in the epicstudios repo) against salted hashes. Its icon is the orange shield, so it's easy to tell apart from the launcher.
Since 1.3.12 every Epic Launcher sends this for anti-cheat (always on). Players are told in a one-time notice and in Settings > Privacy. Build:
`npx electron-builder --win portable --config admin-panel/electron-builder.yml --publish never` (the release workflow does this and attaches `Epic-Admin-Panel-<version>.exe`).
