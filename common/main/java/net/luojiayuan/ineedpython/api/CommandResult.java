package net.luojiayuan.ineedpython.api;

import java.util.List;

/** Structured result of a command dispatched from Python. */
public final class CommandResult {

    public final boolean success;
    public final int result;
    public final String error;
    /** Feedback messages produced by the command (success / failure / system messages), in order. */
    public final List<String> messages;
    /** Convenience view of {@link #messages}: all lines joined with {@code "\n"} (empty when none). */
    public final String output;

    private CommandResult(boolean success, int result, String error, List<String> messages) {
        this.success = success;
        this.result = result;
        this.error = error;
        this.messages = messages == null ? List.of() : List.copyOf(messages);
        this.output = String.join("\n", this.messages);
    }

    public static CommandResult success(int result) {
        return success(result, List.of());
    }

    public static CommandResult success(int result, List<String> messages) {
        return new CommandResult(true, result, null, messages);
    }

    public static CommandResult failure(String error) {
        return failure(error, List.of());
    }

    public static CommandResult failure(String error, List<String> messages) {
        return new CommandResult(false, 0, error, messages);
    }

    @Override
    public String toString() {
        return "CommandResult{success=" + success + ", result=" + result + ", error=" + error
                + ", messages=" + messages + "}";
    }
}
