package com.github.groundbreakingmc.gigachat.common.config;

import org.jetbrains.annotations.NotNull;

/**
 * A config value that cannot be used. The message names the file and the path, so the server
 * owner can find it without a stack trace.
 */
public final class ConfigException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param fileName the file, relative to the plugin folder
     * @param path     the path inside the file
     * @param problem  what is wrong with the value
     */
    public ConfigException(@NotNull String fileName, @NotNull String path, @NotNull String problem) {
        super(fileName + ", '" + path + "': " + problem);
    }

    /**
     * Creates the exception for a whole file, such as one that is not valid YAML.
     *
     * @param fileName the file, relative to the plugin folder
     * @param problem  what is wrong with the file
     */
    public ConfigException(@NotNull String fileName, @NotNull String problem) {
        super(fileName + ": " + problem);
    }
}
