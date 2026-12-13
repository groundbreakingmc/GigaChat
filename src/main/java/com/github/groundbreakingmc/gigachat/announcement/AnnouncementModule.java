package com.github.groundbreakingmc.gigachat.announcement;

import com.github.groundbreakingmc.gigachat.common.schedule.AnnouncementTimes;
import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.placeholder.PlaceholderRegistry;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import com.github.groundbreakingmc.mylib.scheduler.PluginScheduler;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Announcements sent to everyone at an interval, and {@code /announcements} to stop them.
 */
public final class AnnouncementModule implements GigaModule {

    private final Plugin plugin;
    private final PlayerDataStore players;
    private final MessageDeletion deletion;
    private final Integrations integrations;
    private final PluginScheduler scheduler;
    private final AnnouncementTimes times;
    private final CommandBinding command;
    private final ToggleCommand executor;
    private volatile AnnouncementSettings settings;
    private PluginScheduler.Task timer;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the shared services
     */
    public AnnouncementModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.players = plugin.players();
        this.deletion = plugin.deletion();
        this.integrations = plugin.integrations();
        this.scheduler = plugin.scheduler();
        this.times = plugin.announcementTimes();
        this.command = new CommandBinding(plugin);
        this.executor = new ToggleCommand(this, this.players);
        this.addPlaceholders(plugin.placeholders());
    }

    /**
     * Adds {@code announcements_hidden}, whether a player turned announcements off, and
     * {@code announcement_next}, the time left before the next one, empty when none is planned.
     */
    private void addPlaceholders(PlaceholderRegistry placeholders) {
        placeholders.add(this, "announcements_hidden", player -> this.players.get(player).has(PlayerFlag.HIDE_ANNOUNCEMENTS));
        placeholders.add(this, "announcement_next", player -> {
            final long next = this.times.next();
            return next == 0 ? null : Duration.ofMillis(Math.max(0, next - System.currentTimeMillis()));
        });
    }

    /**
     * Returns the settings in use.
     *
     * @return the current settings
     */
    @NotNull AnnouncementSettings settings() {
        return this.settings;
    }

    @Override
    public @NotNull String id() {
        return "announcements";
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final AnnouncementSettings loaded = AnnouncementSettings.load(this.plugin, configs, this.integrations);
        return () -> {
            this.settings = loaded;
            this.command.bind(loaded.toggleCommand(), configs.commandCooldown().guard(this.executor));

            // A new timer starts the list from the beginning with the new interval.
            if (this.timer != null) this.timer.cancel();
            final Announcer announcer = new Announcer(loaded, this.players, this.deletion);
            final boolean any = !loaded.announcements().isEmpty();
            this.times.planned(any ? System.currentTimeMillis() + loaded.intervalMillis() : 0);
            this.timer = this.scheduler.asyncTimer(task -> {
                // Whether a timer survives an exception is up to the server, so none may escape.
                try {
                    final long now = System.currentTimeMillis();
                    if (announcer.announceNext()) this.times.sent(now);
                    this.times.planned(any ? now + loaded.intervalMillis() : 0);
                } catch (RuntimeException e) {
                    this.plugin.getLogger().log(Level.SEVERE, "Could not send an announcement", e);
                }
            }, loaded.intervalMillis(), loaded.intervalMillis(), TimeUnit.MILLISECONDS);
        };
    }

    @Override
    public void disable() {
        if (this.timer != null) {
            this.timer.cancel();
            this.timer = null;
        }
        this.times.planned(0);
        this.command.unbind();
    }
}
