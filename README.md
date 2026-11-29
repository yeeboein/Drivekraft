# Drivekraft

**[⬇ Download from Releases](https://github.com/yeeboein/Drivekraft/releases)** (one release per Minecraft version) · also on [Modrinth](https://modrinth.com/mod/drivekraft) once approved

**Play your Minecraft worlds from a USB drive.** Drivekraft is a Fabric mod for **Minecraft 1.21.11, 26.1, 26.2 and 26.3** that adds a
**Drivekraft Worlds** menu to the world selection screen. It shows every world on your plugged-in USB drives.
You can play a world straight off the stick, or play it on the computer and save it back to the stick
afterwards. Worlds can also be packed into a single **`.drivekraft` file**: double-click it and the world opens in Minecraft.

If you want to, you can also connect **your own server** (Drivekraft doesn't provide a free hosted one). Server worlds
are saved only to your server. If you play offline, they upload by themselves once you're back online.

---

## Features

| | |
|---|---|
| **USB worlds right in Singleplayer** | Your USB worlds are listed in the normal Singleplayer list under a *Drivekraft Worlds (USB)* heading (even if you have no worlds on the computer). Select one and press **Play from USB** |
| **Start in Drivekraft** | The first time you start the game, Drivekraft asks whether **Singleplayer** should open Drivekraft Worlds. Change it any time in Settings; *This Computer* always gets you to the normal list |
| **Automatic .drivekraft files** | Every world you play gets an up-to-date `.drivekraft` file in `Downloads/Drivekraft Worlds`: made when the world is created and refreshed every time you leave it. Turn it off with *Auto File* in Settings |
| **Double-click to play** | `.drivekraft` files open with Minecraft by default and show the Drivekraft icon: set up automatically on first start (your user only, no admin rights) |
| **Drivekraft Worlds menu** | A button in *Singleplayer → Select World* (and an icon next to *Singleplayer* on the title screen) opens a Minecraft-style list of every world on your USB drives, unsaved worlds, and your server's worlds |
| **Two play modes** (per world) | **Play from USB**: the world is read and written straight on the drive, and nothing is left on the computer. **Save to USB**: the world runs from a local copy (faster, and survives a wobbly plug) and is saved back to the drive every few minutes and when you leave |
| **Only uses its own folder** | Drivekraft only writes inside `Drivekraft/` on the drive and never touches your other files. It always leaves free space (256 MB by default), and you can cap its total size |
| **`.drivekraft` files** | One file holds the whole world (zip: `drivekraft.json` + `icon.png` + `world/`). You can double-click it, drag it onto the menu, or open it with *Add World → Open .drivekraft File* |
| **Create on USB** | Makes a new world with the normal Create World screen and stores it on the drive |
| **Turn any existing world into a Drivekraft world** | Select a world in the normal world list and click **→ Drivekraft** (or use *Add World* in the Drivekraft menu). You can copy or move it to a USB drive as a folder or as a `.drivekraft` file, or **Save as File…** anywhere on your computer, no USB needed |
| **Your own server** | Optional. Set a URL and token in Settings. Uploads go through an offline queue and retry every 30 s, and conflicts are kept as a "(conflict copy)" instead of being overwritten |
| **Crash / unplug safety** | Every copied session is written to disk before play starts. If saving back fails (drive unplugged, drive full, crash), the world shows up as **"Not saved to its drive yet"** with *Retry Save*, *Keep on This PC* or *Discard* |
| **Unplug warning** | You get a warning toast if the drive is pulled out while a world is running from it, and a "safe to unplug" toast once a world has been saved |

### Tools (select a world → *Tools*)

- **Back Up Now / Backups…**: dated snapshots in `Drivekraft/backups/<world>/`. Old ones are pruned automatically, and you can restore one (the current state is backed up first)
- **Check World**: makes sure `level.dat` can be read, checks region file structure and archive CRCs
- **Make .drivekraft File ⇄ Unpack to Folder**
- **Copy to This PC**: adds a copy to your normal singleplayer list
- **Export .drivekraft…**: saves a copy anywhere using a native save dialog
- **Upload to Server / Download to USB / Delete from Server**
- **Rename**, **Open Folder**, **Delete**

### Commands (in game)

```
/drivekraft status   what is running, where it saves, drive and server state
/drivekraft sync     save the world back to the USB right now (Save to USB mode)
/drivekraft drives   list detected drives and free space
/drivekraft menu     open the Drivekraft Worlds menu (from the main menu)
```

### Settings

Default play mode · auto-save interval · space to keep free · max Drivekraft size per drive · backups to keep ·
backup on open · unplug reminder · show all drives (Windows USB SSDs that report as "fixed") · extra drive folders
(SD cards, network shares) · server URL + token with **Test** · **Register .drivekraft Files**

---

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) for your Minecraft version and put
   [Fabric API](https://modrinth.com/mod/fabric-api) for that version in your `mods` folder.
2. Download the jar for your version. Every Minecraft version has its own [release](https://github.com/yeeboein/Drivekraft/releases)
   and put it in `.minecraft/mods`:

   | Minecraft | Release |
   |---|---|
   | 26.3 | [`drivekraft-mc26.3.jar`](https://github.com/yeeboein/Drivekraft/releases/tag/mc-26.3) |
   | 26.2 | [`drivekraft-mc26.2.jar`](https://github.com/yeeboein/Drivekraft/releases/tag/mc-26.2) |
   | 26.1 – 26.1.2 | [`drivekraft-mc26.1.jar`](https://github.com/yeeboein/Drivekraft/releases/tag/mc-26.1) |
   | 1.21.11 | [`drivekraft-mc1.21.11.jar`](https://github.com/yeeboein/Drivekraft/releases/tag/mc-1.21.11) |

3. Start the game and click the Drivekraft icon to the left of **Singleplayer**, or go to **Singleplayer** and click
   **Drivekraft Worlds** (top left).

### Double-click `.drivekraft` files

This happens **automatically** the first time you start the game with Drivekraft (and again after updates): `.drivekraft` files get the Drivekraft icon and open with Minecraft. You can also redo it with **Drivekraft Worlds → Settings → Register .drivekraft Files**, or turn it off with `"autoRegisterFileType": false` in `.minecraft/drivekraft/config.json`. This works on Windows (only for your user,
no admin needed), Linux (freedesktop MIME + `.desktop`) and macOS (it creates `~/Applications/Drivekraft Opener.app`.
To finish, right-click a file → *Get Info* → *Open with* → *Change All*).

What happens when you double-click:

- **Minecraft is already open**: the world starts within a second.
- **Minecraft is closed**: your launcher is started, and the world boots as soon as the game reaches the title screen.
  Normally that's the official launcher, where you still click Play. To skip that step, set
  `launchCommand` in `~/.drivekraft/opener.properties`. For example, with Prism Launcher:
  `launchCommand=prismlauncher -l "My Instance"`

You can do the same from a terminal: `java -jar drivekraft-mc26.3.jar open "My World.drivekraft"`
(`info <file>` prints a world file's manifest, `register` registers the file type).

---

## What goes on the drive

```
USB drive/
├── your own files...                 ← never touched
├── Some World.drivekraft             ← .drivekraft files in the top level are listed too
└── Drivekraft/
    ├── worlds/<World>/               ← world folders (playable straight from the drive)
    ├── <World>.drivekraft            ← packed worlds
    ├── backups/<world id>/*.drivekraft
    └── .play/                        ← temporary while a .drivekraft is played from the drive
```

On this computer, Drivekraft keeps its working data in `.minecraft/drivekraft/`: `config.json`, `staging/`
(worlds being played in *Save to USB* mode), `sessions/` (crash recovery) and `outbox/` (server uploads waiting
for a connection).

---

## Your own server (optional)

USB drives are the default. A server is something you host yourself. The reference server is a single Java file
with no dependencies, in [`server/`](server/):

```bash
java server/DrivekraftServer.java --token "a-long-random-secret" --port 8765 --dir ./drivekraft-data
```

or with Docker:

```bash
docker build -t drivekraft-server server/
```

```bash
docker run -d -e DRIVEKRAFT_TOKEN="a-long-random-secret" -v drivekraft:/data -p 8765:8765 drivekraft-server
```

Then in game go to **Settings** and enter the URL (e.g. `https://my-server.example:8765`) and the token, then press **Test**.
If the server can be reached from the internet, put it behind HTTPS (Caddy, nginx, a tunnel…).

How server worlds behave:

- They're stored **only on the server**. While you play, a temporary copy is kept on the computer.
- When you leave the world it's packed into the outbox and uploaded. **No internet?** It stays in the outbox and uploads
  automatically when the connection comes back, and opening the world again offline continues from the newest copy.
- If the server copy was changed from somewhere else in the meantime, your version is uploaded as
  *"Name (conflict copy)"*, so nothing is overwritten.

The API is small enough to put behind your own backend: `GET /api/ping`, `GET /api/worlds`,
`GET|PUT|DELETE /api/worlds/{id}` (PUT takes `?name=` and an optional `X-Drivekraft-Base: <sha256>`, and answers 409 on conflict),
all with `Authorization: Bearer <token>`.

---

## Building

You need **Java 25** to build (Gradle 9 and Fabric Loom run on it).

```bash
./gradlew build
```

This builds one jar per Minecraft version and collects them in `build/libs/`. To build or run just one version:

```bash
./gradlew :26.3:build
```

```bash
./gradlew :1.21.1:runClient
```

### Project layout

| Folder | What's in it |
|---|---|
| `common/` | Everything that doesn't depend on the Minecraft version: drives, `.drivekraft` files, backups, sessions, server sync, the double-click opener |
| `yarn/` | Screens and game hooks for Minecraft 1.21.11 (Yarn names). It still carries `//#if MC >= ...` markers that build back to 1.16 if older versions are ever re-added |
| `mojmap/` | Screens and game hooks for Minecraft 26.x (Mojang's official names, no remapping), shared by the 26.1, 26.2 and 26.3 builds |
| `versions/<mc>/` | One folder per Minecraft version: its Minecraft, mappings and Fabric API versions and the versions the jar accepts. Each becomes its own jar and its own GitHub release |
| `gradle/preprocess.gradle` | The tiny preprocessor that turns `yarn/` into source for one Minecraft version |
| `server/` | The optional self-hosted sync server |

Version markers look like this, and are resolved per build:

```java
//#if MC >= 1.21.2
CreateWorldScreen.show(client, this);
//#else
CreateWorldScreen.create(client, this);
//#endif
```

Version-specific type names are written as placeholders that the build replaces: `GuiCtx` (what screens draw with),
`GuiTip` (tooltip type) and `GuiWidget` (base widget class).

## Security

- **Your other files are never touched.** Drivekraft only writes inside its own `Drivekraft/` folder on a drive and never fills a drive (it keeps free space in reserve).
- **World files from other people are handled defensively:** archives can't write outside their folder (zip-slip protection), unpacking stops before a "zip bomb" could fill your disk, and symlinks are never followed when copying, packing or uploading, so a world can't pull in files from elsewhere on your computer.
- **Your server token** is stored only in `.minecraft/drivekraft/config.json` (readable only by you on macOS/Linux), is never sent over plain `http://` to the internet, and is never forwarded through redirects.
- **The reference server** requires a 16+ character token, compares it in constant time, blocks an address for 10 minutes after 10 wrong tokens, validates every world id and caps upload sizes. Put it behind HTTPS if it is reachable from the internet.
- **Double-click registration** only changes your own user's settings (no admin rights) and escapes every path it writes.

Found a security problem? Please open a private security advisory on GitHub instead of a public issue (see `SECURITY.md`).

## License

MIT
