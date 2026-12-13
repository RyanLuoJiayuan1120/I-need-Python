package net.luojiayuan.ineedpython.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.luojiayuan.ineedpython.INeedPythonRuntime;

/** Fabric entrypoint. */
public final class INeedPythonFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server ->
                INeedPythonRuntime.start("fabric"));
        ServerLifecycleEvents.SERVER_STOPPING.register(server ->
                INeedPythonRuntime.stop());
    }
}
