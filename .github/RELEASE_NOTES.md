<p align="center">
  <img src="https://raw.githubusercontent.com/yeeboein/Drivekraft/main/docs/img/icon.png" width="96" alt="Drivekraft icon">
</p>

<h2 align="center">Drivekraft: your Minecraft worlds on a USB stick</h2>

<p align="center">
  <b>Minecraft 1.21.1</b> · Fabric · Windows / macOS / Linux<br>
  <a href="https://yeeboein.github.io/Drivekraft/">Download page</a> · <a href="https://github.com/yeeboein/Drivekraft#readme">Full guide</a>
</p>

![The Drivekraft Worlds menu](https://raw.githubusercontent.com/yeeboein/Drivekraft/main/docs/img/menu.png)

## ⬇ Which file do I download?

| File | What it is |
|---|---|
| **`drivekraft.jar`** | **The mod. This is the one you want.** Put it in your `mods` folder |
| `drivekraft-<version>.jar` | The same mod with the version in the file name |
| `DrivekraftServer.java` | Optional: run your own sync server (see the guide). Most people don't need this |

You also need **[Fabric Loader](https://fabricmc.net/use/)** and **[Fabric API](https://modrinth.com/mod/fabric-api)** for Minecraft **1.21.1**.

## ✨ Features

- **Drivekraft Worlds menu**: every world on your plugged-in USB drives, in a Minecraft-style list (icon next to *Singleplayer*, or *Singleplayer → Drivekraft Worlds*)
- **Play from USB** (straight off the stick) or **Save to USB** (play on the PC, auto-saved back to the stick), chosen per world
- **Your other files stay safe**: Drivekraft only uses its own `Drivekraft/` folder, always leaves free space, and you can cap its size
- **`.drivekraft` world files**: a whole world in one file. Double-click it to play
- **Turn any existing world into a Drivekraft world**: select it and click **→ Drivekraft**
- **Backups & recovery**: dated backups with restore. If the stick is unplugged mid-save, your world is kept safe on the PC
- **Tools**: check a world for damage, convert between folder and file, export, rename, copy to this PC
- **Your own server (optional)**: sync to a server you host. If you're offline it uploads once you're back online. There's no free hosted server
- **Commands**: `/drivekraft status`, `/drivekraft sync`, `/drivekraft drives`

## 🛠 Install

1. Install **Fabric Loader** for **1.21.1** with the [Fabric installer](https://fabricmc.net/use/).
2. Put **`drivekraft.jar`** and **Fabric API** in your mods folder:
   - Windows: `%appdata%\.minecraft\mods`
   - macOS: `~/Library/Application Support/minecraft/mods`
   - Linux: `~/.minecraft/mods`
3. Start Minecraft with the **fabric-loader-1.21.1** profile, plug in your USB drive, and click the Drivekraft icon next to **Singleplayer**.

*Optional:* to make `.drivekraft` files open on double-click, go to **Drivekraft Worlds → Settings → Register .drivekraft Files**.

---

<sub>Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.</sub>
