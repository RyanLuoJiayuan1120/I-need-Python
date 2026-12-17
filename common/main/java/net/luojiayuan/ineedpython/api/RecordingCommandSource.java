package net.luojiayuan.ineedpython.api;

import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.network.chat.Component;

/**
 * A {@link CommandSource} that captures every feedback component a command
 * emits (success, failure and system messages) and optionally forwards it to
 * the original source so the console / player still sees the output.
 */
final class RecordingCommandSource implements CommandSource {

    private final CommandSource delegate;
    private final List<String> messages;
    private final boolean forward;

    RecordingCommandSource(CommandSource delegate, List<String> messages, boolean forward) {
        this.delegate = delegate;
        this.messages = messages;
        this.forward = forward;
    }

    @Override
    public void sendSystemMessage(Component component) {
        if (component != null) {
            messages.add(component.getString());
        }
        if (forward && delegate != null) {
            delegate.sendSystemMessage(component);
        }
    }

    @Override
    public boolean acceptsSuccess() {
        return !forward || delegate == null || delegate.acceptsSuccess();
    }

    @Override
    public boolean acceptsFailure() {
        return !forward || delegate == null || delegate.acceptsFailure();
    }

    @Override
    public boolean shouldInformAdmins() {
        return forward && delegate != null && delegate.shouldInformAdmins();
    }

    @Override
    public boolean alwaysAccepts() {
        return !forward || delegate == null || delegate.alwaysAccepts();
    }
}
