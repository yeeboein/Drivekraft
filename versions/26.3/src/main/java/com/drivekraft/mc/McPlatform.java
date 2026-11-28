package com.drivekraft.mc;

import com.drivekraft.platform.Platform;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Minecraft 26.x implementation of the shared {@link Platform}. */
public class McPlatform implements Platform {
    @Override
    public Map<String, LevelInfo> readLevels(Path savesDir) {
        Map<String, LevelInfo> out = new HashMap<>();
        try {
            LevelStorageSource storage = LevelStorageSource.createDefault(savesDir);
            for (LevelSummary s : storage.loadLevelSummaries(storage.findLevelCandidates()).join()) {
                out.put(s.getLevelId(), new LevelInfo(s.getLevelName(), s.getLastPlayed(), s.isHardcore(), s.getWorldVersionName().getString()));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    @Override
    public void checkLevelDat(Path levelDat) throws IOException {
        CompoundTag level = NbtIo.readCompressed(levelDat, NbtAccounter.unlimitedHeap());
        if (!level.contains("Data")) throw new IOException("level.dat has no Data section");
    }

    @Override
    public void renameLevel(Path worldDir, String newName) throws IOException {
        LevelStorageSource storage = LevelStorageSource.createDefault(worldDir.getParent());
        try (LevelStorageSource.LevelStorageAccess access = storage.createAccess(worldDir.getFileName().toString())) {
            access.renameLevel(newName);
        }
    }

    @Override
    public Path localSavesDir() {
        return Minecraft.getInstance().getLevelSource().getBaseDir();
    }

    @Override
    public String gameVersion() {
        return SharedConstants.getCurrentVersion().name();
    }

    @Override
    public void toast(boolean warning, String titleKey, String bodyKey, Object... args) {
        Component title = Component.translatable(titleKey);
        Component body = Component.translatable(bodyKey, args);
        if (warning) Toasts.warn(title, body);
        else Toasts.info(title, body);
    }
}
