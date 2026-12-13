package net.luojiayuan.ineedpython.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.loader.api.FabricLoader;
import net.luojiayuan.ineedpython.INeedPythonRuntime;
import net.luojiayuan.ineedpython.runtime.EventData;
import net.luojiayuan.ineedpython.runtime.EventNames;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

/** Fabric entrypoint: lifecycle, tick, player events and datapack reload detection. */
public final class INeedPythonFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server ->
                INeedPythonRuntime.start(server, FabricLoader.getInstance().getGameDir()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server ->
                INeedPythonRuntime.stop());
        ServerTickEvents.END_SERVER_TICK.register(server ->
                INeedPythonRuntime.tick());
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            INeedPythonRuntime.dispatch(EventNames.PLAYER_JOIN, EventData.player(
                    EventNames.PLAYER_JOIN,
                    player.getName().getString(),
                    player.getUUID().toString()));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.getPlayer();
            INeedPythonRuntime.dispatch(EventNames.PLAYER_LEAVE, EventData.player(
                    EventNames.PLAYER_LEAVE,
                    player.getName().getString(),
                    player.getUUID().toString()));
        });
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(
                new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public Identifier getFabricId() {
                        return Identifier.fromNamespaceAndPath("ineedpython", "datapack_scripts");
                    }

                    @Override
                    public void onResourceManagerReload(ResourceManager manager) {
                        INeedPythonRuntime.markDatapacksChanged();
                    }
                });
    }
}
