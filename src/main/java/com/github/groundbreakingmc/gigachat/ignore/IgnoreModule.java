package com.github.groundbreakingmc.gigachat.ignore;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.command.CommandBinding;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /ignore}: edits the ignore lists that chat and private messages respect.
 *
 * <p>Switching this module off removes the command only; lists already set still apply.
 */
public final class IgnoreModule implements GigaModule {

    /** The file that holds the settings, in its {@code ignore} section, beside the other personal settings. */
    private static final String FILE = "preferences.yml";
    private static final double VERSION = 1.0;

    private final Plugin plugin;
    private final CommandBinding command;
    private final IgnoreCommand executor;
    private volatile IgnoreSettings settings;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the shared services
     */
    public IgnoreModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.command = new CommandBinding(plugin);
        this.executor = new IgnoreCommand(plugin, this, plugin.players(), plugin.visibility());
    }

    /**
     * Returns the settings in use.
     *
     * @return the current settings
     */
    @NotNull IgnoreSettings settings() {
        return this.settings;
    }

    @Override
    public @NotNull String id() {
        return "ignore";
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final IgnoreSettings loaded = IgnoreSettings.load(configs.files().get(FILE, VERSION), configs);
        return () -> {
            this.settings = loaded;
            this.command.bind(loaded.command(), this.executor, configs.commandCooldown());
        };
    }

    @Override
    public void disable() {
        this.command.unbind();
    }
}
