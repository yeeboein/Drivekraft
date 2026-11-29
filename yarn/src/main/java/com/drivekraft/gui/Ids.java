package com.drivekraft.gui;

import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.nio.file.Path;

/** Identifiers and OS helpers that changed between Minecraft versions. */
public final class Ids {
    private Ids() {}

    public static Identifier of(String namespace, String path) {
        //#if MC >= 1.21
        return Identifier.of(namespace, path);
        //#else
        return new Identifier(namespace, path);
        //#endif
    }

    public static Identifier vanilla(String path) {
        return of("minecraft", path);
    }

    /** Opens a folder or file in the system file manager. */
    public static void openPath(Path path) {
        //#if MC >= 1.21
        Util.getOperatingSystem().open(path);
        //#else
        Util.getOperatingSystem().open(path.toFile());
        //#endif
    }
}
