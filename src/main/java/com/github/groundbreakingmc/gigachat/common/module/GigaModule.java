package com.github.groundbreakingmc.gigachat.common.module;

import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.mylib.config.Config;
import org.jetbrains.annotations.NotNull;

/**
 * One feature of the plugin: chat, private messages, announcements, admin commands.
 *
 * <p>A module owns everything of its feature: its listeners, commands, files and state. Other
 * modules reach shared data through the {@code common} package, never through each other.
 *
 * <p>Loading happens in two steps so that the plugin changes nothing unless every module loads:
 * {@link #load} reads and checks the settings without touching the server, and the action it
 * returns applies them. The {@link ModuleManager} runs the actions only after every module loaded,
 * and calls these methods from one thread at a time.
 */
public interface GigaModule {

    /**
     * Returns the module's name, used as its switch in {@code config.yml} under {@code modules}
     * and as the section of its messages in {@code messages.yml}.
     *
     * @return a short lowercase name
     */
    @NotNull String id();

    /**
     * Tells whether the module may be switched off in {@code config.yml}.
     *
     * @return {@code false} for modules the plugin cannot work without
     */
    default boolean canBeDisabled() {
        return true;
    }

    /**
     * Tells whether the module should run, as {@code config.yml} says.
     *
     * @param config {@code config.yml}
     * @return by default, {@code true} if the module cannot be disabled or its switch under
     *         {@code modules} is on
     */
    default boolean wanted(@NotNull Config config) {
        return !this.canBeDisabled() || config.boolOr("modules." + this.id(), true);
    }

    /**
     * Reads and checks the module's settings. Changes nothing: no listener, command or setting
     * is touched until the returned action runs.
     *
     * @param configs the freshly loaded shared files
     * @return applies the settings: starts the module if it is not running, or switches it to them
     * @throws com.github.groundbreakingmc.mylib.config.exception.ConfigException if a setting cannot be used
     */
    @NotNull Runnable load(@NotNull SharedConfigs configs);

    /**
     * Stops the module: unregisters its listeners and commands and releases its state.
     */
    void disable();
}
