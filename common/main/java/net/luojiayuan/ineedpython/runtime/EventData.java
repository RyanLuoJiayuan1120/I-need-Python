package net.luojiayuan.ineedpython.runtime;

/** Simple, platform-neutral payload passed to Python event callbacks. */
public final class EventData {

    public final String event;
    public final PlayerInfo player;
    public final String message;
    public final long tick;
    public final String detail;

    private EventData(String event, PlayerInfo player, String message, long tick, String detail) {
        this.event = event;
        this.player = player;
        this.message = message;
        this.tick = tick;
        this.detail = detail;
    }

    public static EventData simple(String event, String detail) {
        return new EventData(event, null, null, 0L, detail);
    }

    public static EventData tick(long tick) {
        return new EventData(EventNames.TICK, null, null, tick, null);
    }

    public static EventData player(String event, String name, String uuid) {
        return new EventData(event, new PlayerInfo(name, uuid), null, 0L, null);
    }

    public static EventData chat(String name, String uuid, String message) {
        return new EventData(EventNames.PLAYER_CHAT, new PlayerInfo(name, uuid), message, 0L, null);
    }

    public static final class PlayerInfo {
        public final String name;
        public final String uuid;

        private PlayerInfo(String name, String uuid) {
            this.name = name;
            this.uuid = uuid;
        }
    }
}
