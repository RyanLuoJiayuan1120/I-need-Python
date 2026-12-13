package net.luojiayuan.ineedpython.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.List;
import net.luojiayuan.ineedpython.INeedPythonRuntime;
import net.luojiayuan.ineedpython.config.ConfigSupport;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /ineedpython diagnostic and control command. */
public final class AdminCommand {

    private AdminCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("ineedpython")
                .requires(AdminCommand::permitted)
                .then(Commands.literal("list")
                        .executes(context -> reply(context.getSource(), INeedPythonRuntime.describeNamespaces())))
                .then(Commands.literal("status")
                        .executes(context -> reply(context.getSource(), INeedPythonRuntime.describeNamespaces()))
                        .then(Commands.argument("namespace", StringArgumentType.word())
                                .executes(context -> reply(context.getSource(), List.of(
                                        INeedPythonRuntime.describeNamespace(
                                                StringArgumentType.getString(context, "namespace")))))))
                .then(Commands.literal("errors")
                        .then(Commands.argument("namespace", StringArgumentType.word())
                                .executes(context -> reply(context.getSource(),
                                        INeedPythonRuntime.errors(
                                                StringArgumentType.getString(context, "namespace"))))))
                .then(Commands.literal("enable")
                        .then(Commands.argument("namespace", StringArgumentType.word())
                                .executes(context -> {
                                    String namespace = StringArgumentType.getString(context, "namespace");
                                    INeedPythonRuntime.setNamespaceEnabled(namespace, true);
                                    return reply(context.getSource(),
                                            List.of("Enabled namespace '" + namespace + "' (applies on reload)."));
                                })))
                .then(Commands.literal("disable")
                        .then(Commands.argument("namespace", StringArgumentType.word())
                                .executes(context -> {
                                    String namespace = StringArgumentType.getString(context, "namespace");
                                    INeedPythonRuntime.setNamespaceEnabled(namespace, false);
                                    return reply(context.getSource(),
                                            List.of("Disabled namespace '" + namespace + "'."));
                                })))
                .then(Commands.literal("reload")
                        .executes(context -> {
                            INeedPythonRuntime.reloadNow();
                            return reply(context.getSource(), List.of("Reloaded datapack Python namespaces."));
                        }));
    }

    /** Console always passes; players need operator status. */
    private static boolean permitted(CommandSourceStack source) {
        try {
            if (source.getEntity() instanceof ServerPlayer player) {
                return source.getServer().getPlayerList().isOp(player.nameAndId());
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static int reply(CommandSourceStack source, List<String> lines) {
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }
}
