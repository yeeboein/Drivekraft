package com.drivekraft.opener;

import com.drivekraft.Drivekraft;
import com.drivekraft.config.DrivekraftConfig;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Makes .drivekraft files open with Minecraft (showing the Drivekraft icon) without anyone pressing a button:
 * done once per Drivekraft version when the game starts. Only the current user's settings are changed.
 * Turn it off with "autoRegisterFileType": false in the config.
 */
public final class FileTypeSetup {
    private FileTypeSetup() {}

    public static void autoRegister() {
        DrivekraftConfig cfg = DrivekraftConfig.get();
        if (!cfg.autoRegisterFileType) return;
        var mod = FabricLoader.getInstance().getModContainer(Drivekraft.MOD_ID);
        if (mod.isEmpty()) return;
        String version = mod.get().getMetadata().getVersion().getFriendlyString();
        if (version.equals(cfg.fileTypeRegisteredFor)) return;
        Path jar = mod.get().getOrigin().getPaths().get(0);
        if (!Files.isRegularFile(jar) || !jar.toString().endsWith(".jar")) return; // development environment
        Path java = Paths.get(ProcessHandle.current().info().command().orElse("java"));
        Drivekraft.io().execute(() -> {
            try {
                String result = FileAssociation.register(jar, java);
                cfg.fileTypeRegisteredFor = version;
                cfg.save();
                Drivekraft.LOG.info("File type: {}", result);
            } catch (Exception e) {
                Drivekraft.LOG.warn("Could not register the .drivekraft file type: {}", String.valueOf(e.getMessage()));
            }
        });
    }
}
