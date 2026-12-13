package net.luojiayuan.ineedpython.api;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Read-only access to materialized datapack files plus a writable state dir. */
public final class FilesApi {

    private final Path scriptDir;
    private final Path stateDir;

    public FilesApi(Path scriptDir, Path stateDir) {
        this.scriptDir = scriptDir.toAbsolutePath().normalize();
        this.stateDir = stateDir.toAbsolutePath().normalize();
    }

    public String read(String relativePath) {
        return readFrom(scriptDir, relativePath);
    }

    public String readState(String relativePath) {
        return readFrom(stateDir, relativePath);
    }

    public boolean exists(String relativePath) {
        return Files.isRegularFile(resolve(scriptDir, relativePath));
    }

    public boolean existsState(String relativePath) {
        return Files.isRegularFile(resolve(stateDir, relativePath));
    }

    public void writeState(String relativePath, String content) {
        Path target = resolve(stateDir, relativePath);
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write state file " + relativePath, e);
        }
    }

    public String statePath() {
        return stateDir.toString();
    }

    public String scriptPath() {
        return scriptDir.toString();
    }

    private static String readFrom(Path base, String relativePath) {
        Path target = resolve(base, relativePath);
        try {
            return Files.readString(target, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read file " + relativePath, e);
        }
    }

    private static Path resolve(Path base, String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new IllegalArgumentException("path must not be blank");
        }
        Path target = base.resolve(relativePath.replace('\\', '/')).normalize();
        if (!target.startsWith(base)) {
            throw new IllegalArgumentException("path escapes the namespace directory: " + relativePath);
        }
        return target;
    }
}
