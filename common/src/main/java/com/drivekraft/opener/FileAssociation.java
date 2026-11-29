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

    private static String windows(Path jar, Path java) throws IOException, InterruptedException {
        Path javaw = java.resolveSibling("javaw.exe");
        if (!Files.exists(javaw)) javaw = java;
        String command = "\"" + javaw + "\" -jar \"" + jar + "\" open \"%1\"";
        String reg = "Windows Registry Editor Version 5.00\r\n\r\n"
                + "[HKEY_CURRENT_USER\\Software\\Classes\\.drivekraft]\r\n@=\"Drivekraft.World\"\r\n\r\n"
                + "[HKEY_CURRENT_USER\\Software\\Classes\\Drivekraft.World]\r\n@=\"Drivekraft World\"\r\n\r\n"
                + "[HKEY_CURRENT_USER\\Software\\Classes\\Drivekraft.World\\DefaultIcon]\r\n@=" + regString(javaw + ",0") + "\r\n\r\n"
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
                    <glob pattern="*.drivekraft"/>
                  </mime-type>
                </mime-info>
                """);
        Files.writeString(apps.resolve("drivekraft-opener.desktop"), "[Desktop Entry]\n"
                + "Type=Application\n"
                + "Name=Drivekraft\n"
                + "Comment=Play a Drivekraft world in Minecraft\n"
                + "Exec=" + desktopQuote(java.toString()) + " -jar " + desktopQuote(jar.toString()) + " open %f\n"
                + "MimeType=application/x-drivekraft;\n"
                + "Terminal=false\n"
                + "NoDisplay=true\n"
                + "Categories=Game;\n");
        List<String> notes = new ArrayList<>();
        tryRun(notes, "update-mime-database", share.resolve("mime").toString());
        tryRun(notes, "update-desktop-database", apps.toString());
        tryRun(notes, "xdg-mime", "default", "drivekraft-opener.desktop", "application/x-drivekraft");
        return "Registered .drivekraft for your user" + (notes.isEmpty() ? "." : " (" + String.join(", ", notes) + ").");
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
        tryRun(new ArrayList<>(), "plutil", "-replace", "CFBundleIdentifier", "-string", "com.drivekraft.opener", plist.toString());
        tryRun(new ArrayList<>(), "plutil", "-replace", "CFBundleDocumentTypes", "-json",
                "[{\"CFBundleTypeExtensions\":[\"drivekraft\"],\"CFBundleTypeName\":\"Drivekraft World\",\"CFBundleTypeRole\":\"Viewer\",\"LSHandlerRank\":\"Owner\"}]",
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
