package net.luojiayuan.ineedpython.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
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
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(net.luojiayuan.ineedpython.command.AdminCommand.build()));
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
        ServerMessageEvents.CHAT_MESSAGE.register((message, player, params) ->
                INeedPythonRuntime.dispatch(EventNames.PLAYER_CHAT, EventData.chat(
                        player.getName().getString(),
                        player.getUUID().toString(),
                        message.decoratedContent().getString())));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            String position = entity.level().dimension().identifier()
                    + " " + entity.getBlockX() + " " + entity.getBlockY() + " " + entity.getBlockZ();
            if (entity instanceof ServerPlayer player) {
                INeedPythonRuntime.dispatch(EventNames.PLAYER_DEATH, EventData.death(
                        player.getName().getString(), player.getUUID().toString(),
                        String.valueOf(source.getMsgId())));
            } else {
                INeedPythonRuntime.dispatch(EventNames.ENTITY_DEATH, EventData.entityDeath(
                        String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                                .getKey(entity.getType())),
                        position));
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                INeedPythonRuntime.dispatch(EventNames.PLAYER_RESPAWN, EventData.respawn(
                        newPlayer.getName().getString(), newPlayer.getUUID().toString())));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) ->
                INeedPythonRuntime.dispatch(EventNames.PLAYER_CHANGE_DIMENSION, EventData.changeDimension(
                        player.getName().getString(), player.getUUID().toString(),
                        origin.dimension().identifier().toString(),
                        destination.dimension().identifier().toString())));
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) ->
                INeedPythonRuntime.dispatch(EventNames.BLOCK_BREAK, EventData.block(
                        EventNames.BLOCK_BREAK,
                        player.getName().getString(), player.getUUID().toString(),
                        String.valueOf(net.minecraft.core.registries.BuiltInRegistries.BLOCK
                                .getKey(state.getBlock())),
                        world.dimension().identifier() + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ())));
        ServerWorldEvents.LOAD.register((server, world) ->
                INeedPythonRuntime.dispatch(EventNames.WORLD_LOAD, EventData.world(
                        EventNames.WORLD_LOAD, world.dimension().identifier().toString())));
        ServerWorldEvents.UNLOAD.register((server, world) ->
                INeedPythonRuntime.dispatch(EventNames.WORLD_UNLOAD, EventData.world(
                        EventNames.WORLD_UNLOAD, world.dimension().identifier().toString())));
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
