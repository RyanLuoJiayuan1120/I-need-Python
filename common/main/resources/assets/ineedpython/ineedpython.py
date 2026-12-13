"""I need Python! runtime helpers injected into every datapack namespace."""

__all__ = [
    "on_load", "on_unload", "on_reload",
    "on_server_starting", "on_server_started", "on_server_stopping", "on_server_stopped",
    "on_world_load", "on_world_unload",
    "on_tick",
    "on_player_join", "on_player_leave", "on_player_chat", "on_player_death",
    "on_player_respawn", "on_player_change_dimension",
    "on_block_break", "on_block_place", "on_entity_death", "on_advancement_grant",
    "command",
]

_handlers = {}
_commands = []


def _register(event, fn, every=0):
    if not callable(fn):
        raise TypeError("@%s expects a callable, got %r" % (event, fn))
    _handlers.setdefault(event, []).append((fn, int(every)))
    return fn


def get_handlers(event):
    """Called by the Java runtime after all scripts of a namespace are loaded."""
    return list(_handlers.get(event, ()))


def command(name, permission=0):
    """Registers a custom server command: @command("hello") -> /hello [args...]."""
    def decorator(fn):
        if not callable(fn):
            raise TypeError("@command expects a callable, got %r" % (fn,))
        command_name = str(name).strip().lower()
        if not command_name:
            raise ValueError("command name must not be blank")
        _commands.append((command_name, int(permission), fn))
        return fn
    return decorator


def get_commands():
    """Called by the Java runtime to publish custom commands."""
    return list(_commands)


def _simple(event):
    def decorator(fn):
        return _register(event, fn)
    return decorator


on_load = _simple("load")
on_unload = _simple("unload")
on_reload = _simple("reload")
on_server_starting = _simple("server_starting")
on_server_started = _simple("server_started")
on_server_stopping = _simple("server_stopping")
on_server_stopped = _simple("server_stopped")
on_world_load = _simple("world_load")
on_world_unload = _simple("world_unload")
on_player_join = _simple("player_join")
on_player_leave = _simple("player_leave")
on_player_chat = _simple("player_chat")
on_player_death = _simple("player_death")
on_player_respawn = _simple("player_respawn")
on_player_change_dimension = _simple("player_change_dimension")
on_block_break = _simple("block_break")
on_block_place = _simple("block_place")
on_entity_death = _simple("entity_death")
on_advancement_grant = _simple("advancement_grant")


def on_tick(fn=None, *, every=1):
    if fn is None:
        def decorator(callback):
            return _register("tick", callback, every)
        return decorator
    return _register("tick", fn, every)
