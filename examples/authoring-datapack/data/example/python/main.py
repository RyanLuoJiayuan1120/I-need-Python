from ineedpython import on_load, on_tick, on_player_join, command


@on_load
def init(ctx):
    ctx.logger.info("Example datapack loaded in namespace {}", ctx.namespace)
    ctx.commands.run("say I need Python example loaded")


@on_tick(every=20)
def tick(ctx, event):
    if event.tick % 200 == 0:
        ctx.logger.info("tick {}", event.tick)


@on_player_join
def welcome(ctx, event):
    ctx.commands.run("say welcome " + event.player.name)


@command("hello")
def hello(ctx, args):
    ctx.logger.info("hello command args={}", args)
    ctx.commands.run("say hello " + " ".join(args))
