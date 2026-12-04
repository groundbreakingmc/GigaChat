package com.github.groundbreakingmc.gigachat.ignore;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.placeholder.PlaceholderRegistry;
import com.github.groundbreakingmc.gigachat.common.player.IgnoreList;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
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
        this.addPlaceholders(plugin.placeholders(), plugin.players());
    }

    /**
     * Adds {@code ignored_chat} and {@code ignored_private}, the players a player ignores in chat
     * and in private messages, in alphabetical order, and {@code ignores_chat_<name>} and
     * {@code ignores_private_<name>}, whether they ignore a player.
     */
    private void addPlaceholders(PlaceholderRegistry placeholders, PlayerDataStore players) {
        placeholders.addList(this, "ignored_chat", player -> IgnoreCommand.names(players.get(player).chatIgnores().view()));
        placeholders.addList(this, "ignored_private", player -> IgnoreCommand.names(players.get(player).privateIgnores().view()));
        placeholders.addWithArgument(this, "ignores_chat_", (player, name) -> ignores(players.get(player).chatIgnores(), name));
        placeholders.addWithArgument(this, "ignores_private_", (player, name) -> ignores(players.get(player).privateIgnores(), name));
    }

    /** Whether a list holds the player of a name; {@code false} for a name the server never saw. */
    private static boolean ignores(IgnoreList list, String name) {
        final OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(name);
        return target != null && list.contains(target.getUniqueId());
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
            this.command.bind(loaded.command(), configs.commandCooldown().guard(this.executor));
        };
    }

    @Override
    public void disable() {
        this.command.unbind();
    }
}
