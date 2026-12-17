[中文](README.md)

# I need Python！

Writing Python 3 mods inside Minecraft **data packs**.

- The runtime is provided by [jython-mod](https://github.com/RyanLuoJiayuan1120/jython-mod) (GraalPy); this mod is its **addon mod** and jython-mod must be installed as well;
- Supports **Fabric / NeoForge** (Minecraft 1.21.11, Java 21+);
- Data pack = mod pack: `data/<namespace>/python/scripts.json` declares scripts, and decorators register events and commands;
- Current version: **v0.1**.

> ⚠️ Security model: data pack scripts run with full permissions (they can execute commands, read/write files and access the JVM). **Only run data packs you trust**; opening a world/data pack of unknown origin is equivalent to running unknown code.

## Installation

1. Install **jython-mod** (the Fabric/NeoForge build for the same 1.21.11 version);
2. Put `ineedpython-0.1.jar` into `mods/` (Fabric); for NeoForge use `ineedpython-0.1-neoforge.jar`;
3. Put the data pack into the world's `datapacks/` or the global data pack directory, then start the server.

## Data pack structure

```
my_datapack/
├── pack.mcmeta
└── data/
    └── example/                    # 数据包命名空间
        └── python/
            ├── scripts.json        # 必须：声明要加载的脚本与顺序
            ├── main.py
            └── Lib/                # 可选：纯 Python 第三方包
```

`pack.mcmeta` (1.21.11 data pack format 94.1):

```json
{ "pack": { "description": "My Python datapack", "min_format": [94, 1], "max_format": 94 } }
```

`scripts.json`:

```json
{ "version": 1, "order": ["main.py"] }
```

- A namespace without `scripts.json` does not execute any Python;
- Only the files listed in `order` are loaded and executed; all other files can only be `import`ed;
- The load order is the array order.

## First script

```python
from ineedpython import on_load, on_tick, on_player_join, command

@on_load
def init(ctx):
    ctx.logger.info("Hello from {}", ctx.namespace)
    ctx.commands.run("say datapack python loaded")

@on_tick(every=20)
def tick(ctx, event):
    if event.tick % 200 == 0:
        ctx.logger.info("tick {}", event.tick)

@on_player_join
def welcome(ctx, event):
    ctx.commands.run("say welcome " + event.player.name)

@command("hello")
def hello(ctx, args):
    ctx.commands.run("say hello " + " ".join(args))
```

## Decorators (trigger points)

| Layer | Decorators |
|---|---|
| Lifecycle | `on_load` / `on_unload` / `on_reload` / `on_server_starting` / `on_server_started` / `on_server_stopping` / `on_server_stopped` / `on_world_load` / `on_world_unload` |
| Game events | `on_tick(every=N)` / `on_player_join` / `on_player_leave` / `on_player_chat` / `on_player_death` / `on_player_respawn` / `on_player_change_dimension` / `on_block_break` / `on_block_place` / `on_entity_death` / `on_advancement_grant` |
| Custom commands | `@command("name")` → `/name [args...]`, handler signature `(ctx, args: list[str])` |

- Lifecycle callback signature: `def f(ctx)`;
- Game event callback signature: `def f(ctx, event)`; `event` provides `event.event`, `event.player` (`name`/`uuid`), `event.message`, `event.detail` and `event.tick`;
- All callbacks run on the server main thread; the MVP does not support cancelling or modifying game events.

## The `ctx` API

| Member | Description |
|---|---|
| `ctx.namespace` | The current data pack namespace |
| `ctx.logger.info/warn/error/debug(msg, ...)` | SLF4J logging (use `{}` as the placeholder) |
| `ctx.commands.run(cmd)` | Executes as the server console; returns `CommandResult{success, result, error, messages, output}` and still prints feedback to the console |
| `ctx.commands.runAs(playerName, cmd)` | Executes as an online player; feedback still goes to the player and is captured in the result |
| `ctx.commands.runSilent(cmd)` | Like `run`, but captures the feedback without printing it to the console |
| `ctx.commands.runAsSilent(playerName, cmd)` | Like `runAs`, but suppresses source feedback (see the note below) |
| `ctx.scheduler.after(ticks, fn)` / `ctx.scheduler.every(ticks, fn)` | Main-thread scheduled tasks (`fn` takes no arguments) |
| `ctx.scheduler.runAsync(fn)` | Runs on a background thread (do not touch the world there) |
| `ctx.files.read(path)` / `ctx.files.exists(path)` | Read files inside the data pack (read-only) |
| `ctx.files.readState(path)` / `ctx.files.writeState(path, text)` | Read/write the `state/` persistence directory |

### Reading command output

Besides `success` / `result` / `error`, `CommandResult` exposes:

- `messages`: the feedback messages emitted while the command ran (`List[str]`, in order; success, failure and system messages are all captured);
- `output`: `messages` joined with newlines, handy for logging or text processing.

```python
@on_load
def init(ctx):
    result = ctx.commands.run("seed")
    ctx.logger.info("seed => {} (lines={})", result.output, len(result.messages))

@command("gametime")
def gametime(ctx, args):
    # silent: do not print to the console, only use the result in script
    result = ctx.commands.runSilent("time query gametime")
    ctx.logger.info("gametime => {}", result.output)
```

Note: `run` / `runAs` keep their original behaviour (console / player still see the feedback); they simply also return it. `runSilent` captures console feedback in full and prints nothing. For `runAs` / `runAsSilent`, a few commands that message the player directly (bypassing the `CommandSource` channel) may still appear only in the player's chat and therefore may be missing from `messages` (and cannot be silenced).

When a command throws before producing feedback (syntax / argument errors), `success=false`, `error` carries the reason (e.g. `CommandSyntaxException: ...`) and `messages` may be empty.

File layout: scripts and `Lib/` are materialized to `<gamedir>/jython-datapack/<namespace>/script/`; writable state lives in `.../state/` and is not cleared by `/reload`.

## Dependencies and third-party packages

`Lib/` inside a data pack can hold pure Python packages (`pip install --target ./Lib requests`); at startup they are materialized into an isolated directory and added to `sys.path`. C extensions are not supported.

## Admin commands

| Command | Description |
|---|---|
| `/ineedpython list` | Lists namespaces, script/handler counts and failure counts |
| `/ineedpython status <ns>` | Shows a single namespace |
| `/ineedpython errors <ns>` | Most recent errors |
| `/ineedpython enable/disable <ns>` | Runtime start/stop (writes the config; takes effect after reload) |
| `/ineedpython reload` | Rebuilds all namespaces |

The console is always allowed; players need OP.

## Configuration (`config/ineedpython.json`)

```json
{
  "enabled": true,
  "commandPermissionLevel": 2,
  "maxConsecutiveFailures": 5,
  "callbackTimeoutMs": 250,
  "disabledNamespaces": [],
  "dataRoot": "{gamedir}/jython-datapack",
  "debug": false
}
```

On Fabric, press **K** in game to open the Cloth Config screen; on NeoForge, open it through the Config button in the mod list.

## Reliability

- A single callback exception only affects itself; the traceback is logged;
- After a namespace reaches the consecutive-failure threshold it is disabled by the circuit breaker (restore it with `/ineedpython enable` or a reload);
- A single callback exceeding `callbackTimeoutMs` logs a warning;
- **Infinite loops are not forcibly interrupted**: an infinite loop in a main-thread script hangs the server; the risk is borne by the author.

## Relationship to jython-mod

- jython-mod must be installed; this mod does not bundle GraalPy (the jar is very small);
- The reused runtime API artifact: `jython-mod-runtime-api` (source lives on jython-mod's `feat/runtime-api` branch and has been published to mavenLocal/Cloudflare Maven);
- This project and jython-mod's `jymods/` modules do not affect each other and can be used together.

## Build

```bash
./gradlew build neoforgeJar
# Fabric:    build/libs/ineedpython-0.1.jar
# NeoForge:  build/libs/ineedpython-0.1-neoforge.jar
```

Requires JDK 21 (GraalPy recommends JDK 25 for an optimized runtime, but JDK 21 can run in interpreted mode).

## Limitations (v0.1)

- Paper is not supported (the runtime API is not exposed on that platform);
- Runtime registration of items/blocks/dimensions is not supported (the registry is frozen before the data pack loads);
- Event cancellation, object-level MC API (McReflect/proxies), custom event buses and direct mcfunction-to-Python calls are not supported;
- Cross-namespace `import` is not possible (each namespace has its own Context); use custom commands/files to communicate.

## License

MIT. An example data pack is in `examples/authoring-datapack/`.
