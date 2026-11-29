package com.drivekraft.opener;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Registers {@code .drivekraft} with the operating system so double-clicking a world file runs
 * {@code java -jar drivekraft-opener.jar open <file>}. Only touches the current user's settings.
 */
public final class FileAssociation {
    private FileAssociation() {}

    /**
     * @param modJar the Drivekraft mod jar (it doubles as the opener)
     * @param java   the java executable to run it with
     * @return a human readable description of what was done
     */
    public static String register(Path modJar, Path java) throws IOException, InterruptedException {
        if (!Files.isRegularFile(modJar) || !modJar.toString().endsWith(".jar")) {
            throw new IOException("File type registration needs the built Drivekraft .jar (not available in a dev environment)");
        }
        // Keep a stable copy so updating or removing mods does not break double-clicking.
        for (Path p : new Path[]{modJar, java}) {
            String s = p.toString();
            if (s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0 || s.indexOf('\0') >= 0) throw new IOException("Unsupported characters in path: " + s);
        }
        Path stable = LaunchRequest.home().resolve("drivekraft-opener.jar");
        Files.copy(modJar, stable, StandardCopyOption.REPLACE_EXISTING);
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) return windows(stable, java);
        if (os.contains("mac")) return mac(stable, java);
        return linux(stable, java);
    }

    /** The Drivekraft icon (PNG) from inside the jar. */
    static byte[] iconPng() throws IOException {
        try (var in = FileAssociation.class.getResourceAsStream("/assets/drivekraft/icon.png")) {
            if (in == null) throw new IOException("Drivekraft icon missing from the jar");
            return in.readAllBytes();
        }
    }

    /** A Windows .ico holding the PNG icon (supported since Windows Vista). */
    static byte[] icoFromPng(byte[] png) {
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(6 + 16 + png.length).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.putShort((short) 0).putShort((short) 1).putShort((short) 1);            // reserved, type icon, 1 image
        int w = ((png[16] & 0xFF) << 24) | ((png[17] & 0xFF) << 16) | ((png[18] & 0xFF) << 8) | (png[19] & 0xFF); // PNG IHDR width
        int h = ((png[20] & 0xFF) << 24) | ((png[21] & 0xFF) << 16) | ((png[22] & 0xFF) << 8) | (png[23] & 0xFF);
        b.put((byte) (w >= 256 ? 0 : w)).put((byte) (h >= 256 ? 0 : h)).put((byte) 0).put((byte) 0); // size (0 = 256), no palette
        b.putShort((short) 1).putShort((short) 32);                               // planes, bits per pixel
        b.putInt(png.length).putInt(6 + 16);                                      // image size, offset
        b.put(png);
        return b.array();
    }

    private static String windows(Path jar, Path java) throws IOException, InterruptedException {
        Path javaw = java.resolveSibling("javaw.exe");
        if (!Files.exists(javaw)) javaw = java;
        Path ico = LaunchRequest.home().resolve("drivekraft.ico");
        Files.write(ico, icoFromPng(iconPng()));
        String command = "\"" + javaw + "\" -jar \"" + jar + "\" open \"%1\"";
        String reg = "Windows Registry Editor Version 5.00\r\n\r\n"
                + "[HKEY_CURRENT_USER\\Software\\Classes\\.drivekraft]\r\n@=\"Drivekraft.World\"\r\n\r\n"
                + "[HKEY_CURRENT_USER\\Software\\Classes\\Drivekraft.World]\r\n@=\"Drivekraft World\"\r\n\r\n"
                + "[HKEY_CURRENT_USER\\Software\\Classes\\Drivekraft.World\\DefaultIcon]\r\n@=" + regString(ico.toString()) + "\r\n\r\n"
                + "[HKEY_CURRENT_USER\\Software\\Classes\\Drivekraft.World\\shell\\open\\command]\r\n@=" + regString(command) + "\r\n";
        Path file = LaunchRequest.home().resolve("register-drivekraft.reg");
        Files.writeString(file, reg, StandardCharsets.UTF_16LE);
        // .reg files must start with a BOM when saved as UTF-16
        byte[] body = Files.readAllBytes(file);
        byte[] withBom = new byte[body.length + 2];
        withBom[0] = (byte) 0xFF;
        withBom[1] = (byte) 0xFE;
        System.arraycopy(body, 0, withBom, 2, body.length);
        Files.write(file, withBom);
        run("reg", "import", file.toString());
        tryRun(new ArrayList<>(), "ie4uinit.exe", "-show"); // refresh Explorer's icons
        return "Registered .drivekraft for your Windows user. Double-click a world file to play it.";
    }

    /** Quotes an argument for a freedesktop .desktop Exec line (escaping quotes, backslashes, $, ` and %). */
    static String desktopQuote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '`' || c == '$' || c == '\\') b.append('\\');
            if (c == '%') b.append('%');
            b.append(c);
        }
        return b.append('"').toString();
    }

    /** An AppleScript string literal. */
    static String appleString(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String regString(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String linux(Path jar, Path java) throws IOException, InterruptedException {
        Path share = Paths.get(System.getProperty("user.home"), ".local", "share");
        Path mime = share.resolve("mime").resolve("packages");
        Path apps = share.resolve("applications");
        Files.createDirectories(mime);
        Files.createDirectories(apps);
        Files.writeString(mime.resolve("drivekraft.xml"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <mime-info xmlns="http://www.freedesktop.org/standards/shared-mime-info">
                  <mime-type type="application/x-drivekraft">
                    <comment>Drivekraft World</comment>
                    <icon name="application-x-drivekraft"/>
                    <glob pattern="*.drivekraft"/>
                  </mime-type>
                </mime-info>
                """);
        Path icons = share.resolve("icons").resolve("hicolor");
        Path mimeIcon = icons.resolve("128x128").resolve("mimetypes").resolve("application-x-drivekraft.png");
        Path appIcon = icons.resolve("128x128").resolve("apps").resolve("drivekraft.png");
        Files.createDirectories(mimeIcon.getParent());
        Files.createDirectories(appIcon.getParent());
        byte[] png = iconPng();
        Files.write(mimeIcon, png);
        Files.write(appIcon, png);
        Files.writeString(apps.resolve("drivekraft-opener.desktop"), "[Desktop Entry]\n"
                + "Type=Application\n"
                + "Name=Drivekraft\n"
                + "Comment=Play a Drivekraft world in Minecraft\n"
                + "Exec=" + desktopQuote(java.toString()) + " -jar " + desktopQuote(jar.toString()) + " open %f\n"
                + "MimeType=application/x-drivekraft;\n"
                + "Icon=drivekraft\n"
                + "Terminal=false\n"
                + "NoDisplay=true\n"
                + "Categories=Game;\n");
        List<String> notes = new ArrayList<>();
        tryRun(notes, "update-mime-database", share.resolve("mime").toString());
        tryRun(notes, "update-desktop-database", apps.toString());
        List<String> xdg = new ArrayList<>();
        tryRun(xdg, "xdg-mime", "default", "drivekraft-opener.desktop", "application/x-drivekraft");
        if (!xdg.isEmpty()) setDefaultAppDirectly(); // no xdg-mime: write the default-app entry ourselves
        tryRun(new ArrayList<>(), "gtk-update-icon-cache", "-f", "-t", icons.toString());
        return "Registered .drivekraft for your user" + (notes.isEmpty() ? "." : " (" + String.join(", ", notes) + ").");
    }

    /** Adds "application/x-drivekraft=drivekraft-opener.desktop" to ~/.config/mimeapps.list [Default Applications]. */
    static void setDefaultAppDirectly() throws IOException {
        Path file = Paths.get(System.getProperty("user.home"), ".config", "mimeapps.list");
        Files.createDirectories(file.getParent());
        List<String> lines = Files.exists(file) ? new ArrayList<>(Files.readAllLines(file)) : new ArrayList<>();
        lines.removeIf(l -> l.startsWith("application/x-drivekraft="));
        int section = lines.indexOf("[Default Applications]");
        if (section < 0) {
            if (!lines.isEmpty()) lines.add("");
            lines.add("[Default Applications]");
            section = lines.size() - 1;
        }
        lines.add(section + 1, "application/x-drivekraft=drivekraft-opener.desktop");
        Files.write(file, lines);
    }

    private static String mac(Path jar, Path java) throws IOException, InterruptedException {
        Path app = Paths.get(System.getProperty("user.home"), "Applications", "Drivekraft Opener.app");
        Files.createDirectories(app.getParent());
        String script = "on open theFiles\n"
                + "  repeat with f in theFiles\n"
                + "    do shell script quoted form of " + appleString(java.toString()) + " & \" -jar \" & quoted form of " + appleString(jar.toString())
                + " & \" open \" & quoted form of (POSIX path of f) & \" > /dev/null 2>&1 &\"\n"
                + "  end repeat\n"
                + "end open\n";
        Path scpt = LaunchRequest.home().resolve("opener.applescript");
        Files.writeString(scpt, script);
        run("osacompile", "-o", app.toString(), scpt.toString());
        Path plist = app.resolve("Contents").resolve("Info.plist");
        // file icon: build an .icns from the PNG with the built-in sips tool
        Path png = LaunchRequest.home().resolve("drivekraft-icon.png");
        Files.write(png, iconPng());
        Path icns = app.resolve("Contents").resolve("Resources").resolve("drivekraft.icns");
        Files.createDirectories(icns.getParent());
        tryRun(new ArrayList<>(), "sips", "-s", "format", "icns", png.toString(), "--out", icns.toString());
        tryRun(new ArrayList<>(), "plutil", "-replace", "CFBundleIconFile", "-string", "drivekraft", plist.toString());
        tryRun(new ArrayList<>(), "plutil", "-replace", "CFBundleIdentifier", "-string", "com.drivekraft.opener", plist.toString());
        tryRun(new ArrayList<>(), "plutil", "-replace", "CFBundleDocumentTypes", "-json",
                "[{\"CFBundleTypeExtensions\":[\"drivekraft\"],\"CFBundleTypeName\":\"Drivekraft World\",\"CFBundleTypeRole\":\"Viewer\",\"LSHandlerRank\":\"Owner\",\"CFBundleTypeIconFile\":\"drivekraft\"}]",
                plist.toString());
        tryRun(new ArrayList<>(), "/System/Library/Frameworks/CoreServices.framework/Frameworks/LaunchServices.framework/Support/lsregister", "-f", app.toString());
        return "Created ~/Applications/Drivekraft Opener.app. Right-click a .drivekraft file > Get Info > Open with > Drivekraft Opener > Change All.";
    }

    private static void run(String... cmd) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) throw new IOException(cmd[0] + " failed: " + out.trim());
    }

    private static void tryRun(List<String> notes, String... cmd) throws InterruptedException {
        try {
            run(cmd);
        } catch (IOException e) {
            notes.add(cmd[0] + " not available");
        }
    }
}
