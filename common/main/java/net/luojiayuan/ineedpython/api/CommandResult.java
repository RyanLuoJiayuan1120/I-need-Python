package net.luojiayuan.ineedpython.api;

/** Structured result of a command dispatched from Python. */
public final class CommandResult {

    public final boolean success;
    public final int result;
    public final String error;

    private CommandResult(boolean success, int result, String error) {
        this.success = success;
        this.result = result;
        this.error = error;
    }

    public static CommandResult success(int result) {
        return new CommandResult(true, result, null);
    }

    public static CommandResult failure(String error) {
        return new CommandResult(false, 0, error);
    }

    @Override
    public String toString() {
        return "CommandResult{success=" + success + ", result=" + result + ", error=" + error + "}";
    }
}
