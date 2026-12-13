package net.luojiayuan.ineedpython.runtime;

import java.util.List;
import java.util.Set;

/** Canonical event names shared by the Java runtime and the Python decorators. */
public final class EventNames {

    public static final String LOAD = "load";
    public static final String UNLOAD = "unload";
    public static final String RELOAD = "reload";
    public static final String SERVER_STARTING = "server_starting";
    public static final String SERVER_STARTED = "server_started";
    public static final String SERVER_STOPPING = "server_stopping";
    public static final String SERVER_STOPPED = "server_stopped";
    public static final String WORLD_LOAD = "world_load";
    public static final String WORLD_UNLOAD = "world_unload";
    public static final String TICK = "tick";
    public static final String PLAYER_JOIN = "player_join";
    public static final String PLAYER_LEAVE = "player_leave";
    public static final String PLAYER_CHAT = "player_chat";
    public static final String PLAYER_DEATH = "player_death";
    public static final String PLAYER_RESPAWN = "player_respawn";
    public static final String PLAYER_CHANGE_DIMENSION = "player_change_dimension";
    public static final String BLOCK_BREAK = "block_break";
    public static final String BLOCK_PLACE = "block_place";
    public static final String ENTITY_DEATH = "entity_death";
    public static final String ADVANCEMENT_GRANT = "advancement_grant";

    public static final List<String> ALL = List.of(
            LOAD, UNLOAD, RELOAD, SERVER_STARTING, SERVER_STARTED, SERVER_STOPPING,
            SERVER_STOPPED, WORLD_LOAD, WORLD_UNLOAD, TICK, PLAYER_JOIN, PLAYER_LEAVE,
            PLAYER_CHAT, PLAYER_DEATH, PLAYER_RESPAWN, PLAYER_CHANGE_DIMENSION,
            BLOCK_BREAK, BLOCK_PLACE, ENTITY_DEATH, ADVANCEMENT_GRANT);

    private static final Set<String> KNOWN = Set.of(
            LOAD, UNLOAD, RELOAD, SERVER_STARTING, SERVER_STARTED, SERVER_STOPPING,
            SERVER_STOPPED, WORLD_LOAD, WORLD_UNLOAD, TICK, PLAYER_JOIN, PLAYER_LEAVE,
            PLAYER_CHAT, PLAYER_DEATH, PLAYER_RESPAWN, PLAYER_CHANGE_DIMENSION,
            BLOCK_BREAK, BLOCK_PLACE, ENTITY_DEATH, ADVANCEMENT_GRANT);

    private EventNames() {
    }

    public static boolean isKnown(String event) {
        return KNOWN.contains(event);
    }

    /** Lifecycle callbacks receive only {@code ctx}; game events receive {@code (ctx, event)}. */
    public static boolean isLifecycle(String event) {
        return LOAD.equals(event) || UNLOAD.equals(event) || RELOAD.equals(event)
                || SERVER_STARTING.equals(event) || SERVER_STARTED.equals(event)
                || SERVER_STOPPING.equals(event) || SERVER_STOPPED.equals(event)
                || WORLD_LOAD.equals(event) || WORLD_UNLOAD.equals(event);
    }
}
