package net.luojiayuan.ineedpython.neoforge;

import net.luojiayuan.ineedpython.INeedPythonRuntime;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** NeoForge entrypoint. */
@Mod(INeedPythonRuntime.MOD_ID)
public final class INeedPythonNeoForge {

    public INeedPythonNeoForge(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) ->
                INeedPythonRuntime.start("neoforge"));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) ->
                INeedPythonRuntime.stop());
    }
}
