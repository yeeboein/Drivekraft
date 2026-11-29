package com.drivekraft.mc;

import com.drivekraft.platform.ServerHandle;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.WorldSavePath;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public record McServer(MinecraftServer server) implements ServerHandle {
    @Override
    public Path worldRoot() {
        return server.getSavePath(WorldSavePath.ROOT);
    }

    @Override
    public String levelName() {
        return server.getSaveProperties().getLevelName();
    }

    @Override
    public void saveAll() {
        //#if MC >= 1.18
        server.saveAll(true, true, true);
        //#else
        server.save(true, true, true);
        //#endif
    }

    @Override
    public Runnable freezeSaving() {
        Map<ServerWorld, Boolean> previous = new HashMap<>();
        for (ServerWorld w : server.getWorlds()) {
            previous.put(w, w.savingDisabled);
            w.savingDisabled = true;
        }
        return () -> previous.forEach((w, v) -> w.savingDisabled = v);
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
