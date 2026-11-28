package com.drivekraft.opener;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Entry point of the mod jar when run with plain Java (this is what double-clicking a .drivekraft file runs):
 * <pre>
 *   java -jar drivekraft.jar open  MyWorld.drivekraft   - play the world (starts Minecraft if needed)
 *   java -jar drivekraft.jar register                   - register the .drivekraft file type
 *   java -jar drivekraft.jar info  MyWorld.drivekraft   - print what is inside a world file
 * </pre>
 * If Minecraft is already open the world starts right away. Otherwise your launcher is started and the
 * world opens as soon as the game reaches the title screen. Set {@code launchCommand} in
 * {@code ~/.drivekraft/opener.properties} to start a specific launcher or instance (e.g. Prism Launcher with
 * {@code prismlauncher -l "My Instance"}) so the game boots without clicking Play.
 */
public final class DrivekraftOpener {
    private DrivekraftOpener() {}

    public static void main(String[] args) {
        try {
            if (args.length >= 2 && args[0].equalsIgnoreCase("open")) {
                open(Paths.get(args[1]));
            } else if (args.length == 1 && args[0].toLowerCase(Locale.ROOT).endsWith(".drivekraft")) {
                open(Paths.get(args[0]));
            } else if (args.length >= 1 && args[0].equalsIgnoreCase("register")) {
                Path self = Paths.get(DrivekraftOpener.class.getProtectionDomain().getCodeSource().getLocation().toURI());
                Path java = Paths.get(ProcessHandle.current().info().command().orElse("java"));
                say(FileAssociation.register(self, java));
            } else if (args.length >= 2 && args[0].equalsIgnoreCase("info")) {
                info(Paths.get(args[1]));
            } else {
                System.out.println("""
                        Drivekraft - play Minecraft worlds from a USB drive.
                        This jar is a Fabric mod: put it in your .minecraft/mods folder.

                        Command line:
                          java -jar drivekraft.jar open <world.drivekraft>
                          java -jar drivekraft.jar register
                          java -jar drivekraft.jar info <world.drivekraft>
                        """);
            }
        } catch (Exception e) {
            fail("Drivekraft could not open the world:\n" + e.getMessage());
        }
    }

    private static void info(Path file) throws IOException {
        try (var zip = new java.util.zip.ZipFile(file.toFile())) {
            var e = zip.getEntry("drivekraft.json");
            if (e == null) throw new IOException("Not a Drivekraft world file");
            System.out.println(new String(zip.getInputStream(e).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            System.out.println(zip.size() + " entries");
        }
    }

    private static void open(Path file) throws IOException {
        if (!Files.isRegularFile(file)) throw new IOException("File not found: " + file);
        LaunchRequest.write(file.toAbsolutePath());
        if (LaunchRequest.gameRunning()) return; // the running game picks it up within a second
        startGame();
    }

    private static void startGame() throws IOException {
        Properties props = new Properties();
        Path cfg = LaunchRequest.home().resolve("opener.properties");
        if (Files.exists(cfg)) {
            try (var in = Files.newBufferedReader(cfg)) {
                props.load(in);
            }
        } else {
            props.setProperty("launchCommand", "");
            try (var out = Files.newBufferedWriter(cfg)) {
                props.store(out, " Command used to start Minecraft when a .drivekraft file is opened and the game is closed.\n"
                        + " Empty = start the official Minecraft Launcher.\n"
                        + " Example (Prism Launcher, boots straight into the game):  launchCommand=prismlauncher -l \"My Instance\"");
            }
        }
        String custom = props.getProperty("launchCommand", "").trim();
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        boolean mac = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
        if (!custom.isEmpty()) {
            if (windows) new ProcessBuilder("cmd", "/c", custom).start();
            else new ProcessBuilder("sh", "-c", custom + " >/dev/null 2>&1 &").start();
            return;
        }
        for (List<String> cmd : defaultLaunchers(windows, mac)) {
            try {
                if (windows && !cmd.get(0).equals("explorer.exe") && !Files.exists(Paths.get(cmd.get(0)))) continue;
                new ProcessBuilder(cmd).start();
                return;
            } catch (IOException ignored) {
            }
        }
        fail("Couldn't find a Minecraft launcher. Open Minecraft (with Drivekraft installed) and the world will start,\n"
                + "or set launchCommand in " + cfg);
    }

    private static List<List<String>> defaultLaunchers(boolean windows, boolean mac) {
        List<List<String>> list = new ArrayList<>();
        if (windows) {
            String pf86 = System.getenv().getOrDefault("ProgramFiles(x86)", "C:\\Program Files (x86)");
            String local = System.getenv().getOrDefault("LOCALAPPDATA", "");
            list.add(List.of(pf86 + "\\Minecraft Launcher\\MinecraftLauncher.exe"));
            list.add(List.of(local + "\\Programs\\PrismLauncher\\prismlauncher.exe"));
            list.add(List.of("explorer.exe", "shell:AppsFolder\\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft"));
        } else if (mac) {
            list.add(List.of("open", "-a", "Minecraft"));
            list.add(List.of("open", "-a", "PrismLauncher"));
        } else {
            list.add(List.of("minecraft-launcher"));
            list.add(List.of("prismlauncher"));
            list.add(List.of("flatpak", "run", "com.mojang.Minecraft"));
        }
        return list;
    }

    private static void say(String msg) {
        System.out.println(msg);
        dialog(msg, false);
    }

    private static void fail(String msg) {
        System.err.println(msg);
        dialog(msg, true);
        System.exit(1);
    }

    private static void dialog(String msg, boolean error) {
        try {
            if (!java.awt.GraphicsEnvironment.isHeadless() && System.console() == null) {
                javax.swing.JOptionPane.showMessageDialog(null, msg, "Drivekraft",
                        error ? javax.swing.JOptionPane.ERROR_MESSAGE : javax.swing.JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (Throwable ignored) {
        }
    }
}
