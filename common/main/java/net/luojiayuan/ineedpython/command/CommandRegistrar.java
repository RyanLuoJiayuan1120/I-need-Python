package net.luojiayuan.ineedpython.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.HashSet;
import java.util.Set;
import net.luojiayuan.ineedpython.INeedPythonRuntime;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Registers datapack-authored commands as top-level Brigadier literals (once per name). */
public final class CommandRegistrar {

    private static final Logger LOGGER = LoggerFactory.getLogger("ineedpython/commands");
    private static final Set<String> REGISTERED = new HashSet<>();

    private CommandRegistrar() {
    }

    public static synchronized void ensureRegistered() {
        var server = INeedPythonRuntime.server();
        if (server == null) {
            return;
        }
        var dispatcher = server.getCommands().getDispatcher();
        for (String name : INeedPythonRuntime.commandNames()) {
            if (name == null || name.isBlank() || name.equals("ineedpython")) {
                continue;
            }
            if (!REGISTERED.add(name)) {
                continue;
            }
            try {
                dispatcher.register(Commands.literal(name)
                        .executes(context -> execute(name, "", context.getSource()))
                        .then(Commands.argument("args", StringArgumentType.greedyString())
                                .executes(context -> execute(name,
                                        StringArgumentType.getString(context, "args"),
                                        context.getSource()))));
                LOGGER.info("Registered datapack command /{}", name);
            } catch (Throwable t) {
                REGISTERED.remove(name);
                LOGGER.error("Failed to register datapack command /{}: {}", name, t.toString());
            }
        }
    }

    private static int execute(String name, String rawArgs, CommandSourceStack source) {
        if (!INeedPythonRuntime.allowedToRun(name, source)) {
            source.sendFailure(Component.literal("You are not allowed to run /" + name));
            return 0;
        }
        boolean handled = INeedPythonRuntime.runCommand(name, rawArgs);
        if (!handled) {
            source.sendFailure(Component.literal("No datapack Python handler for /" + name));
            return 0;
        }
        return 1;
    }
}
