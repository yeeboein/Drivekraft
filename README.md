# Drivekraft

**[⬇ Download page](https://yeeboein.github.io/Drivekraft/)** · [Latest release](https://github.com/yeeboein/Drivekraft/releases/latest)

**Play your Minecraft worlds from a USB drive.** Drivekraft is a Fabric mod for **Minecraft 26.3** and **1.21–1.21.1** that adds a
**Drivekraft Worlds** menu to the world selection screen. It shows every world on your plugged-in USB drives.
You can play a world straight off the stick, or play it on the computer and save it back to the stick
afterwards. Worlds can also be packed into a single **`.drivekraft` file**: double-click it and the world opens in Minecraft.

If you want to, you can also connect **your own server** (Drivekraft doesn't provide a free hosted one). Server worlds
are saved only to your server. If you play offline, they upload by themselves once you're back online.

---

## Features

| | |
|---|---|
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
2. Download the jar for your version from the [latest release](https://github.com/yeeboein/Drivekraft/releases/latest)
   and put it in `.minecraft/mods`:

   | Minecraft | File |
   |---|---|
   | 26.3 | `drivekraft-mc26.3.jar` |
   | 1.21 – 1.21.1 | `drivekraft-mc1.21.1.jar` |

3. Start the game and click the Drivekraft icon to the left of **Singleplayer**, or go to **Singleplayer** and click
   **Drivekraft Worlds** (top left).

### Double-click `.drivekraft` files

Open **Drivekraft Worlds → Settings → Register .drivekraft Files** once. This works on Windows (only for your user,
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
| `versions/26.3/` | Screens and game hooks for Minecraft 26.x (Mojang's official names, no remapping) |
| `versions/1.21.1/` | Screens and game hooks for Minecraft 1.21–1.21.1 (Yarn names) |
| `server/` | The optional self-hosted sync server |

To add another Minecraft version, copy the closest `versions/<mc>/` folder, change its `gradle.properties`, and fix whatever
the compiler reports. The shared code talks to Minecraft only through `common/.../platform/Platform.java`.

## License

MIT
