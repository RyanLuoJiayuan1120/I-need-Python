package net.luojiayuan.ineedpython.neoforge;

import net.luojiayuan.ineedpython.INeedPythonRuntime;
import net.luojiayuan.ineedpython.runtime.EventData;
import net.luojiayuan.ineedpython.runtime.EventNames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** NeoForge entrypoint: lifecycle, tick, player, block, advancement and world events. */
@Mod(INeedPythonRuntime.MOD_ID)
public final class INeedPythonNeoForge {

    public INeedPythonNeoForge(IEventBus modBus) {
        if (net.neoforged.fml.loading.FMLEnvironment.getDist().isClient()) {
            try {
                Class.forName("net.luojiayuan.ineedpython.neoforge.INeedPythonNeoForgeClient")
                        .getMethod("register").invoke(null);
            } catch (Throwable t) {
                org.slf4j.LoggerFactory.getLogger("ineedpython").warn(
                        "Client config screen hook unavailable: {}", t.toString());
            }
        }
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) ->
                INeedPythonRuntime.start(event.getServer(), FMLLoader.getCurrent().getGameDir()));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) ->
                INeedPythonRuntime.stop());
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) ->
                INeedPythonRuntime.tick());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                event.getDispatcher().register(net.luojiayuan.ineedpython.command.AdminCommand.build()));

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            Player player = event.getEntity();
            INeedPythonRuntime.dispatch(EventNames.PLAYER_JOIN, EventData.player(
                    EventNames.PLAYER_JOIN, player.getName().getString(), player.getUUID().toString()));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            Player player = event.getEntity();
            INeedPythonRuntime.dispatch(EventNames.PLAYER_LEAVE, EventData.player(
                    EventNames.PLAYER_LEAVE, player.getName().getString(), player.getUUID().toString()));
        });
        NeoForge.EVENT_BUS.addListener((ServerChatEvent event) -> {
            ServerPlayer player = event.getPlayer();
            INeedPythonRuntime.dispatch(EventNames.PLAYER_CHAT, EventData.chat(
                    player.getName().getString(), player.getUUID().toString(), event.getMessage().getString()));
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            LivingEntity entity = event.getEntity();
            String position = entity.level().dimension().identifier()
                    + " " + entity.getBlockX() + " " + entity.getBlockY() + " " + entity.getBlockZ();
            if (entity instanceof ServerPlayer player) {
                INeedPythonRuntime.dispatch(EventNames.PLAYER_DEATH, EventData.death(
                        player.getName().getString(), player.getUUID().toString(),
                        String.valueOf(event.getSource().getMsgId())));
            } else {
                INeedPythonRuntime.dispatch(EventNames.ENTITY_DEATH, EventData.entityDeath(
                        String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())),
                        position));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            Player player = event.getEntity();
            INeedPythonRuntime.dispatch(EventNames.PLAYER_RESPAWN, EventData.respawn(
                    player.getName().getString(), player.getUUID().toString()));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            Player player = event.getEntity();
            INeedPythonRuntime.dispatch(EventNames.PLAYER_CHANGE_DIMENSION, EventData.changeDimension(
                    player.getName().getString(), player.getUUID().toString(),
                    event.getFrom().identifier().toString(),
                    event.getTo().identifier().toString()));
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent event) -> {
            Player player = event.getPlayer();
            BlockPos pos = event.getPos();
            INeedPythonRuntime.dispatch(EventNames.BLOCK_BREAK, EventData.block(
                    EventNames.BLOCK_BREAK,
                    player.getName().getString(), player.getUUID().toString(),
                    String.valueOf(BuiltInRegistries.BLOCK.getKey(event.getState().getBlock())),
                    pos.getX() + " " + pos.getY() + " " + pos.getZ()));
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent event) -> {
            if (!(event.getEntity() instanceof Player player)) {
                return;
            }
            BlockPos pos = event.getPos();
            INeedPythonRuntime.dispatch(EventNames.BLOCK_PLACE, EventData.block(
                    EventNames.BLOCK_PLACE,
                    player.getName().getString(), player.getUUID().toString(),
                    String.valueOf(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock())),
                    pos.getX() + " " + pos.getY() + " " + pos.getZ()));
        });
        NeoForge.EVENT_BUS.addListener((AdvancementEvent.AdvancementEarnEvent event) -> {
            Player player = event.getEntity();
            INeedPythonRuntime.dispatch(EventNames.ADVANCEMENT_GRANT, EventData.advancement(
                    player.getName().getString(), player.getUUID().toString(),
                    event.getAdvancement().id().toString()));
        });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Load event) -> {
            if (event.getLevel() instanceof Level level) {
                INeedPythonRuntime.dispatch(EventNames.WORLD_LOAD, EventData.world(
                        EventNames.WORLD_LOAD, level.dimension().identifier().toString()));
            }
        });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof Level level) {
                INeedPythonRuntime.dispatch(EventNames.WORLD_UNLOAD, EventData.world(
                        EventNames.WORLD_UNLOAD, level.dimension().identifier().toString()));
            }
        });
    }
}
