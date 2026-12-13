package net.luojiayuan.ineedpython.api;

import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

/** Command dispatch exposed as {@code ctx.commands}. */
public final class CommandsApi {

    private final Supplier<MinecraftServer> serverSupplier;
    private final Logger logger;

    public CommandsApi(Supplier<MinecraftServer> serverSupplier, Logger logger) {
        this.serverSupplier = serverSupplier;
        this.logger = logger;
    }

    /** Runs a command as the server console (permission level 4). */
    public CommandResult run(String command) {
        MinecraftServer server = serverSupplier.get();
        if (server == null) {
            return CommandResult.failure("server is not running");
        }
        if (!server.isSameThread()) {
            throw new IllegalStateException("ctx.commands.run must be called on the server thread");
        }
        try {
            String normalized = command.startsWith("/") ? command.substring(1) : command;
            int result = server.getCommands().getDispatcher()
                    .execute(normalized, server.createCommandSourceStack());
            return CommandResult.success(result);
        } catch (Throwable t) {
            logger.warn("Command failed: {} ({})", command, t.toString());
            return CommandResult.failure(t.toString());
        }
    }

    /** Runs a command as the given online player. */
    public CommandResult runAs(String playerName, String command) {
        MinecraftServer server = serverSupplier.get();
        if (server == null) {
            return CommandResult.failure("server is not running");
        }
        ServerPlayer player = server.getPlayerList().getPlayerByName(playerName);
        if (player == null) {
            return CommandResult.failure("player not found: " + playerName);
        }
        if (!server.isSameThread()) {
            throw new IllegalStateException("ctx.commands.runAs must be called on the server thread");
        }
        try {
            String normalized = command.startsWith("/") ? command.substring(1) : command;
            int result = server.getCommands().getDispatcher()
                    .execute(normalized, player.createCommandSourceStack());
            return CommandResult.success(result);
        } catch (Throwable t) {
            logger.warn("Command failed as {}: {} ({})", playerName, command, t.toString());
            return CommandResult.failure(t.toString());
        }
    }
}
