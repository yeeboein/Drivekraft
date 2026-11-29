# Modrinth listing for Drivekraft

Everything to paste when creating the project at https://modrinth.com (Create a project).

## Create project dialog

| Field | Value |
|---|---|
| Name | `Drivekraft` |
| URL | `drivekraft` |
| Summary | `Save your worlds to a USB stick and play them anywhere. Portable .drivekraft world files, backups and optional self-hosted sync.` |
| Visibility | Public |

## Project settings

| Setting | Value |
|---|---|
| Icon | upload `.github/img/icon.png` |
| Categories | Utility, Storage, Management |
| Client side | Required |
| Server side | Unsupported |
| License | MIT |
| Source code | `https://github.com/yeeboein/Drivekraft` |
| Issue tracker | `https://github.com/yeeboein/Drivekraft/issues` |
| Gallery | add `.github/img/menu.png` (the Drivekraft Worlds menu) |

## Description (paste into the Description tab)

```markdown
# Your Minecraft worlds, on a USB stick

Drivekraft saves your worlds to a USB drive and plays them straight from it. Take a world to a friend's house,
school, or any computer, and keep using the stick for your other files.

![The Drivekraft Worlds menu](https://raw.githubusercontent.com/yeeboein/Drivekraft/main/.github/img/menu.png)

## Features

- **USB worlds right in Singleplayer**: listed under a *Drivekraft Worlds (USB)* heading; select one and press **Play from USB**
- **Start in Drivekraft**: choose on first start whether Singleplayer opens Drivekraft Worlds
- **Automatic .drivekraft files**: every world gets an up-to-date `.drivekraft` file, made when it's created and refreshed whenever you leave
- **Double-click to play**: `.drivekraft` files open with Minecraft and show the Drivekraft icon
- **Drivekraft Worlds menu**: every world on your plugged-in USB drives in a Minecraft-style list
  (icon next to *Singleplayer*, or *Singleplayer → Drivekraft Worlds*)
- **Play from USB** (straight off the stick) or **Save to USB** (play on the PC, auto-saved back to the stick), per world
- **Your other files stay safe**: Drivekraft only uses its own `Drivekraft/` folder, always leaves free space,
  and you can cap its size
- **`.drivekraft` world files**: a whole world in one file. Double-click it to play
- **Turn any existing world into a Drivekraft world**: select it and click **→ Drivekraft**
- **Downloads window**: exported worlds go to your Downloads folder. *Show in Folder* opens it with the file selected,
  ready to drag into a browser or chat
- **Backups & recovery**: dated backups with one-click restore. If the stick is unplugged mid-save, your world is kept
  safe on the PC
- **Your own server (optional)**: sync to a server you host yourself. Offline? It uploads once you're back online.
  There is no hosted server.

## Requirements

- [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api)
- Client side only

## Security

World files from other people are handled defensively (no writing outside the world folder, zip-bomb limits,
symlinks never followed), your server token is never sent unencrypted over the internet, and Drivekraft never
touches files outside its own folder on your drive. Details: [SECURITY.md](https://github.com/yeeboein/Drivekraft/blob/main/SECURITY.md)

---

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
```

## Uploading versions

Versions are uploaded automatically by the GitHub release workflow:

1. Modrinth → Settings → Personal access tokens → create a token with **Create versions**.
2. GitHub repo → Settings → Secrets and variables → Actions → **New repository secret**: name `MODRINTH_TOKEN`, value the token.
3. GitHub repo → Actions → **release** → Run workflow.

Each Minecraft version becomes its own Modrinth version (`1.2.0+1.21.11`, `1.2.0+26.1`, ...) with Fabric API as a
required dependency. Versions already on Modrinth are skipped. If the project URL isn't `drivekraft`, add a repository
variable `MODRINTH_PROJECT` with the URL slug.

After the first upload, press **Submit for review** on the project page. Modrinth moderators approve new projects
before they become public.
