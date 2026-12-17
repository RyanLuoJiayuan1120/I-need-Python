[English](README.en.md)

# I need Python！

在 Minecraft **数据包**里写 Python 3 的模组。

- 运行时由 [jython-mod](https://github.com/RyanLuoJiayuan1120/jython-mod) 提供（GraalPy），本模组是它的**扩展模组**，必须同时安装 jython-mod；
- 支持 **Fabric / NeoForge**（Minecraft 1.21.11，Java 21+）；
- 数据包即模组包：`data/<命名空间>/python/scripts.json` 声明脚本，装饰器注册事件与命令；
- 当前版本：**v0.1**。

> ⚠️ 安全模型：数据包脚本以完整权限运行（可执行命令、读写文件、访问 JVM）。**只运行你信任的数据包**；打开来源不明的世界/数据包等于运行未知代码。

## 安装

1. 安装 **jython-mod**（同版本 1.21.11 的 Fabric/NeoForge 版本）；
2. 将 `ineedpython-0.1.jar` 放入 `mods/`（Fabric）；NeoForge 使用 `ineedpython-0.1-neoforge.jar`；
3. 把数据包放到世界的 `datapacks/` 或全局数据包目录，启动服务器。

## 数据包结构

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

`pack.mcmeta`（1.21.11 数据包格式 94.1）：

```json
{ "pack": { "description": "My Python datapack", "min_format": [94, 1], "max_format": 94 } }
```

`scripts.json`：

```json
{ "version": 1, "order": ["main.py"] }
```

- 没有 `scripts.json` 的命名空间不会执行任何 Python；
- 只有 `order` 中列出的文件会被加载执行，其余文件只能被 `import`；
- 加载顺序即数组顺序。

## 第一个脚本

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

## 装饰器（触发点）

| 层 | 装饰器 |
|---|---|
| 生命周期 | `on_load` / `on_unload` / `on_reload` / `on_server_starting` / `on_server_started` / `on_server_stopping` / `on_server_stopped` / `on_world_load` / `on_world_unload` |
| 游戏事件 | `on_tick(every=N)` / `on_player_join` / `on_player_leave` / `on_player_chat` / `on_player_death` / `on_player_respawn` / `on_player_change_dimension` / `on_block_break` / `on_block_place` / `on_entity_death` / `on_advancement_grant` |
| 自定义命令 | `@command("name")` → `/name [args...]`，处理函数签名 `(ctx, args: list[str])` |

- 生命周期回调签名：`def f(ctx)`；
- 游戏事件回调签名：`def f(ctx, event)`，`event` 提供 `event.event`、`event.player`（`name`/`uuid`）、`event.message`、`event.detail`、`event.tick`；
- 所有回调都在服务端主线程执行；MVP 不支持取消/修改游戏事件。

## `ctx` API

| 成员 | 说明 |
|---|---|
| `ctx.namespace` | 当前数据包命名空间 |
| `ctx.logger.info/warn/error/debug(msg, ...)` | SLF4J 日志（占位符用 `{}`） |
| `ctx.commands.run(cmd)` | 以服务器控制台身份执行；返回 `CommandResult{success, result, error, messages, output}`，命令反馈照常输出到控制台 |
| `ctx.commands.runAs(playerName, cmd)` | 以在线玩家身份执行；反馈照常发给玩家，同时可从返回值读取 |
| `ctx.commands.runSilent(cmd)` | 同 `run`，但捕获命令反馈且不输出到控制台 |
| `ctx.commands.runAsSilent(playerName, cmd)` | 同 `runAs`，但不主动输出反馈（见下方说明） |
| `ctx.scheduler.after(ticks, fn)` / `ctx.scheduler.every(ticks, fn)` | 主线程定时任务（`fn` 无参） |
| `ctx.scheduler.runAsync(fn)` | 后台线程执行（不要在其中操作世界） |
| `ctx.files.read(path)` / `ctx.files.exists(path)` | 读数据包内文件（只读） |
| `ctx.files.readState(path)` / `ctx.files.writeState(path, text)` | 读写 `state/` 持久化目录 |

### 获取命令返回内容

`CommandResult` 除了 `success` / `result` / `error` 之外，还提供：

- `messages`：本次命令执行期间的反馈消息列表（`List[str]`，按产生顺序；成功 / 失败 / 系统消息都会被捕获）；
- `output`：`messages` 用换行符拼接成的字符串，便于直接写日志或做文本处理。

```python
@on_load
def init(ctx):
    result = ctx.commands.run("seed")
    ctx.logger.info("seed => {} (lines={})", result.output, len(result.messages))

@command("gametime")
def gametime(ctx, args):
    # 静默执行：不打印到控制台，只在脚本里使用结果
    result = ctx.commands.runSilent("time query gametime")
    ctx.logger.info("gametime => {}", result.output)
```

说明：`run` / `runAs` 保持原有行为（控制台 / 玩家照常看到命令反馈），只是额外把反馈放进返回值；`runSilent` 对控制台命令的反馈可完整捕获且不输出。`runAs` / `runAsSilent` 下，少数直接把消息发给玩家的命令（不经 `CommandSource` 反馈通道）可能只出现在玩家聊天栏，不会进入 `messages`（也无法被静默）。

命令因语法或参数错误直接抛出异常时，`success=false`、`error` 给出原因（例如 `CommandSyntaxException: ...`），此时 `messages` 可能为空。

文件布局：脚本与 `Lib/` 会物化到 `<gamedir>/jython-datapack/<命名空间>/script/`；可写状态在 `.../state/`，`/reload` 不会清除。

## 依赖与第三方包

数据包内 `Lib/` 可放纯 Python 包（`pip install --target ./Lib requests`），启动时物化到隔离目录并加入 `sys.path`。C 扩展不支持。

## 管理命令

| 命令 | 说明 |
|---|---|
| `/ineedpython list` | 列出命名空间、脚本/处理器数量、失败数 |
| `/ineedpython status <ns>` | 查看单个命名空间 |
| `/ineedpython errors <ns>` | 最近错误 |
| `/ineedpython enable/disable <ns>` | 运行时启停（写入配置，重载后生效） |
| `/ineedpython reload` | 重建全部命名空间 |

控制台始终允许；玩家需要 OP。

## 配置（`config/ineedpython.json`）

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

Fabric 游戏内按 **K** 打开 Cloth Config 配置界面；NeoForge 在模组列表的 Config 按钮打开。

## 可靠性

- 单个回调异常只影响自身，记录 traceback；
- 同一命名空间连续失败达到阈值后熔断禁用（可用 `/ineedpython enable` 或 reload 恢复）；
- 单回调超过 `callbackTimeoutMs` 会记录警告；
- **不会强制中断死循环**：主线程脚本死循环会卡住服务器，风险由作者承担。

## 与 jython-mod 的关系

- 必须安装 jython-mod；本模组不打包 GraalPy（jar 很小）；
- 复用的运行时 API 构件：`jython-mod-runtime-api`（源码在 jython-mod 的 `feat/runtime-api` 分支，已发布到 mavenLocal/Cloudflare Maven）；
- 本项目与 jython-mod 的 `jymods/` 模块互不影响，可同时使用。

## 构建

```bash
./gradlew build neoforgeJar
# Fabric:    build/libs/ineedpython-0.1.jar
# NeoForge:  build/libs/ineedpython-0.1-neoforge.jar
```

需要 JDK 21（GraalPy 推荐 JDK 25 以获得优化运行时，但 JDK 21 可运行于解释模式）。

## 限制（v0.1）

- 不支持 Paper（运行时 API 未在该平台暴露）；
- 不支持运行时注册物品/方块/维度（注册表在数据包加载前已冻结）；
- 不支持事件取消、对象级 MC API（McReflect/代理）、自定义事件总线、mcfunction 直连 Python；
- 跨命名空间不能直接 `import`（每个命名空间独立 Context），可用自定义命令/文件通信。

## 许可证

MIT。示例数据包见 `examples/authoring-datapack/`。
