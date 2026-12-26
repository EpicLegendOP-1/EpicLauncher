# Epic Client

A Minecraft: Java Edition launcher for Windows with instances and Modrinth mods.

## Download
Get the latest version from the [Releases page](../../releases/latest): `Epic-Client-Setup-*.exe` for Windows, `*.deb` for Linux and `*.apk` for Android phones ([source](android)).
If Windows shows "Windows protected your PC", click **More info**, then **Run anyway** (the app isn't code-signed).

## Features
- Epic Client inside Minecraft 1.7.10, 1.8.9, 1.12.2, 1.16.5, 1.21.1, 1.21.11 and 26.x: more than 120 mods, a HUD editor (Right Shift) and a light main menu.
- Epic Rewind: records your gameplay without filming the screen. Split, trim, add text, move the camera anywhere and export an MP4.
- Friends: add friends, chat, and invite them into your own world from another home. The PCs connect directly.
- Create instances: Vanilla, Fabric or Quilt, any Minecraft version. The right Java downloads automatically.
- Browse Modrinth for mods, modpacks, resource packs and shaders. Required dependencies install automatically.
- Add your own `.jar` mods with "Add files" or by drag and drop. Turn mods on or off, delete them, check for updates and update everything at once.
- Import `.mrpack` modpacks.
- Microsoft account sign in, plus local accounts (no Microsoft account needed).
- Live game logs, plus per-instance RAM, Java and window settings.
- Launch control panel that shows every step of starting the game, with live logs. You can minimize it, close it, and reopen it from the status pill.
- "Give Minecraft more of my PC" (Windows, off by default): other programs wait for the game while you play, and picked ones close when it starts.
- Skin selector with a 3D preview and walk, run and fly animations. Save skins, upload one to your account, and switch capes.
- Worlds and Screenshots tabs for every instance.
- Themes (Dark, Light, OLED, Midnight), accent colors, fonts, animations, and click and hover sounds.
- Auto-updates from GitHub Releases. Your instances are kept when you update.

## Build from source
```
npm install
npm start                                  # run in development
npx electron-builder --win nsis    # build the Windows installer
```

Not affiliated with Mojang or Microsoft.

## Activity sharing (anti-cheat)

Since 1.3.12 every Epic Client shares the player's activity with the Epic Studios developer for anti-cheat (always on). Since 1.4.5 this includes the server the player is on right now (no history), and the phone app shares the same. Players are told in a notice before anything is sent, again whenever something is added, and the full list is in Settings > Privacy.

Friends (since 1.5.0, PC only): the friend code, friends, requests and blocked players are kept on the server; messages and invites wait there for at most 14 days. Since 1.5.2, Epic Client players on the same Minecraft server can see and add each other: the player ID there and the friend code are kept for 7 minutes, and one switch turns it off. Friends who play together connect directly and so learn each other's IP address.

Messages (since 1.5.0, PC and phones): while the player is on a server, the in-game mod asks twice a minute for announcements and messages from Epic Studios. What the player writes after `/admin` goes to Epic Studios with their name, not to the Minecraft server. Messages are deleted after 30 days.
