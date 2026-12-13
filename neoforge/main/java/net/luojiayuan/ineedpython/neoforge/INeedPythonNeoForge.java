package net.luojiayuan.ineedpython.neoforge;

import net.luojiayuan.ineedpython.INeedPythonRuntime;
import net.luojiayuan.ineedpython.runtime.EventData;
import net.luojiayuan.ineedpython.runtime.EventNames;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** NeoForge entrypoint. */
@Mod(INeedPythonRuntime.MOD_ID)
public final class INeedPythonNeoForge {

    public INeedPythonNeoForge(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) ->
                INeedPythonRuntime.start(event.getServer(), FMLLoader.getCurrent().getGameDir()));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) ->
                INeedPythonRuntime.stop());
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) ->
                INeedPythonRuntime.tick());
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            Player player = event.getEntity();
            INeedPythonRuntime.dispatch(EventNames.PLAYER_JOIN, EventData.player(
                    EventNames.PLAYER_JOIN,
                    player.getName().getString(),
                    player.getUUID().toString()));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            Player player = event.getEntity();
            INeedPythonRuntime.dispatch(EventNames.PLAYER_LEAVE, EventData.player(
                    EventNames.PLAYER_LEAVE,
                    player.getName().getString(),
                    player.getUUID().toString()));
        });
    }
}
