package com.drivekraft.mc;

import com.drivekraft.platform.Platform;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.nbt.NbtCompound;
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
            for (LevelSummary s : storage.loadSummaries(storage.getLevelList()).join()) {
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
        //#else
        NbtCompound level = NbtIo.readCompressed(levelDat.toFile());
        //#endif
        if (!level.contains("Data")) throw new IOException("level.dat has no Data section");
    }

    @Override
    public void renameLevel(Path worldDir, String newName) throws IOException {
        LevelStorage storage = LevelStorage.create(worldDir.getParent());
        try (LevelStorage.Session s = storage.createSessionWithoutSymlinkCheck(worldDir.getFileName().toString())) {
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
        Text title = Text.translatable(titleKey);
        Text body = Text.translatable(bodyKey, args);
        if (warning) Toasts.warn(title, body);
        else Toasts.info(title, body);
    }
}
