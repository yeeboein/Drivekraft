package com.drivekraft.mc;

import com.drivekraft.platform.ServerHandle;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public record McServer(MinecraftServer server) implements ServerHandle {
    @Override
    public Path worldRoot() {
        return server.getWorldPath(LevelResource.ROOT);
    }

    @Override
    public String levelName() {
        return server.getWorldData().getLevelName();
    }

    @Override
    public void saveAll() {
        server.saveEverything(true, true, true);
    }

    @Override
    public Runnable freezeSaving() {
        Map<ServerLevel, Boolean> previous = new HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            previous.put(level, level.noSave);
            level.noSave = true;
        }
        return () -> previous.forEach((level, v) -> level.noSave = v);
    }

    @Override
    public void execute(Runnable task) {
        server.execute(task);
    }

    @Override
    public Object id() {
        return server;
    }
}
