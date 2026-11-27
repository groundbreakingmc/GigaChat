package com.github.groundbreakingmc.gigachat.admin;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.mylib.updateschecker.UpdatesChecker;
import com.github.groundbreakingmc.gigachat.common.command.CommandBinding;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Server owner commands: {@code /gigachat reload} and {@code /gigachat update}. Always on, since it is how the other modules
 * are switched back on.
 */
public final class AdminModule implements GigaModule {

    private static final List<String> COMMAND = List.of("gigachat");

    private final GigaChat plugin;
    private final CommandBinding command;
    private final UpdatesChecker updates;
    private final GigaChatCommand executor = new GigaChatCommand(this);
    private volatile AdminMessages messages;
    private volatile CommonMessages common;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the command, reloads and checks for updates
     */
    public AdminModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.command = new CommandBinding(plugin);
        this.updates = plugin.updates();
    }

    @Override
    public @NotNull String id() {
        return "admin";
    }

    @Override
    public boolean canBeDisabled() {
        return false;
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final AdminMessages messages = AdminMessages.load(configs);
        final CommonMessages common = configs.common();
        return () -> {
            this.messages = messages;
            this.common = common;
            this.command.bind(COMMAND, this.executor, configs.commandCooldown());
        };
    }

    @Override
    public void disable() {
        this.command.unbind();
    }

    /**
     * Returns the messages in use.
     *
     * @return the current messages
     */
    @NotNull AdminMessages messages() {
        return this.messages;
    }

    /**
     * Returns the shared messages in use.
     *
     * @return the current shared messages
     */
    @NotNull CommonMessages common() {
        return this.common;
    }

    /**
     * Returns the update checker.
     *
     * @return the checker shared with the startup check
     */
    @NotNull UpdatesChecker updates() {
        return this.updates;
    }

    /**
     * Reloads the plugin.
     *
     * @return what failed to load; empty on full success
     */
    @NotNull List<String> reloadAll() {
        return this.plugin.reload();
    }
}
