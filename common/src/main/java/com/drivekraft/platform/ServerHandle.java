package com.drivekraft.platform;

import java.nio.file.Path;

/** A running integrated (singleplayer) server, as seen by the shared session code. */
public interface ServerHandle {
    /** The world folder being played. */
    Path worldRoot();

    String levelName();

    /** Saves everything to disk right now (server thread). */
    void saveAll();

    /** Turns off saving like /save-off and returns an action that restores it (server thread). */
    Runnable freezeSaving();

    /** Runs a task on the server thread. */
    void execute(Runnable task);

    /** Identity of the underlying server object, to match start/stop events. */
    Object id();
}
