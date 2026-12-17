package net.luojiayuan.ineedpython.api;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

/**
 * Command dispatch exposed as {@code ctx.commands}.
 *
 * <p>Every call captures the command's feedback messages into
 * {@link CommandResult#messages} / {@link CommandResult#output}. The
 * {@code run}/{@code runAs} variants keep the original behaviour and forward
 * the feedback to the console or player; the {@code *Silent} variants only
 * record it.</p>
 */
public final class CommandsApi {

    private final Supplier<MinecraftServer> serverSupplier;
    private final Logger logger;

    public CommandsApi(Supplier<MinecraftServer> serverSupplier, Logger logger) {
        this.serverSupplier = serverSupplier;
        this.logger = logger;
    }

    /** Runs a command as the server console (permission level 4), forwarding its feedback to the console. */
    public CommandResult run(String command) {
        return runCommand(command, true);
    }

    /** Runs a command as the server console, capturing its feedback without printing it. */
    public CommandResult runSilent(String command) {
        return runCommand(command, false);
    }

    private CommandResult runCommand(String command, boolean forward) {
        MinecraftServer server = serverSupplier.get();
        if (server == null) {
            return CommandResult.failure("server is not running");
        }
        if (!server.isSameThread()) {
            throw new IllegalStateException("ctx.commands.run must be called on the server thread");
        }
        CommandSourceStack base = server.createCommandSourceStack();
        return execute(server, base, server, command, forward, null);
    }

    /** Runs a command as the given online player, forwarding its feedback to the player as before. */
    public CommandResult runAs(String playerName, String command) {
        return runAsCommand(playerName, command, true);
    }

    /** Runs a command as the given online player, capturing its feedback without forwarding it. */
    public CommandResult runAsSilent(String playerName, String command) {
        return runAsCommand(playerName, command, false);
    }

    private CommandResult runAsCommand(String playerName, String command, boolean forward) {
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
        CommandSourceStack base = player.createCommandSourceStack();
        return execute(server, base, player.commandSource(), command, forward, playerName);
    }

    private CommandResult execute(MinecraftServer server, CommandSourceStack base, CommandSource originalSource,
                                  String command, boolean forward, String playerName) {
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = base.withSource(new RecordingCommandSource(originalSource, messages, forward));
        try {
            String normalized = command.startsWith("/") ? command.substring(1) : command;
            int result = server.getCommands().getDispatcher().execute(normalized, source);
            return CommandResult.success(result, messages);
        } catch (Throwable t) {
            if (playerName == null) {
                logger.warn("Command failed: {} ({})", command, t.toString());
            } else {
                logger.warn("Command failed as {}: {} ({})", playerName, command, t.toString());
            }
            return CommandResult.failure(t.toString(), messages);
        }
    }
}
