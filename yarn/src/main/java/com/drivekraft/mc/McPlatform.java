package com.drivekraft.mc;

import com.drivekraft.gui.Levels;

import com.drivekraft.gui.Txt;
import com.drivekraft.platform.Platform;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
//#if MC >= 1.16.2
import net.minecraft.nbt.NbtCompound;
//#endif
import net.minecraft.nbt.NbtIo;
//#if MC >= 1.20.3
import net.minecraft.nbt.NbtSizeTracker;
//#endif
import net.minecraft.text.Text;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.level.storage.LevelSummary;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Minecraft 1.21.1 implementation of the shared {@link Platform}. */
public class McPlatform implements Platform {
    @Override
    public Map<String, LevelInfo> readLevels(Path savesDir) {
        Map<String, LevelInfo> out = new HashMap<>();
        try {
            LevelStorage storage = LevelStorage.create(savesDir);
            for (LevelSummary s : Levels.summaries(storage)) {
                out.put(s.getName(), new LevelInfo(s.getDisplayName(), s.getLastPlayed(), s.isHardcore(), s.getVersion().getString()));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    @Override
    public void checkLevelDat(Path levelDat) throws IOException {
        //#if MC >= 1.20.3
        NbtCompound level = NbtIo.readCompressed(levelDat, NbtSizeTracker.ofUnlimitedBytes());
        //#elif MC >= 1.16.2
        NbtCompound level = NbtIo.readCompressed(levelDat.toFile());
        //#else
        net.minecraft.nbt.CompoundTag level;
        try (java.io.InputStream in = java.nio.file.Files.newInputStream(levelDat)) {
            level = NbtIo.readCompressed(in);
        }
        //#endif
        if (!level.contains("Data")) throw new IOException("level.dat has no Data section");
    }

    @Override
    public void renameLevel(Path worldDir, String newName) throws IOException {
        LevelStorage storage = LevelStorage.create(worldDir.getParent());
        //#if MC >= 1.20
        try (LevelStorage.Session s = storage.createSessionWithoutSymlinkCheck(worldDir.getFileName().toString())) {
        //#else
        try (LevelStorage.Session s = storage.createSession(worldDir.getFileName().toString())) {
        //#endif
            s.save(newName);
        }
    }

    @Override
    public Path localSavesDir() {
        return MinecraftClient.getInstance().getLevelStorage().getSavesDirectory();
    }

    @Override
    public String gameVersion() {
        //#if MC >= 1.21.6
        return SharedConstants.getGameVersion().name();
        //#else
        return SharedConstants.getGameVersion().getName();
        //#endif
    }

    @Override
    public void toast(boolean warning, String titleKey, String bodyKey, Object... args) {
        Text title = Txt.tr(titleKey);
        Text body = Txt.tr(bodyKey, args);
        if (warning) Toasts.warn(title, body);
        else Toasts.info(title, body);
    }
}
