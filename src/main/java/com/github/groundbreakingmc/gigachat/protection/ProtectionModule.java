package com.github.groundbreakingmc.gigachat.protection;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.config.Durations;
import com.github.groundbreakingmc.gigachat.common.check.Protection;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.mylib.config.Config;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Keeps bots and brand-new players out of chat and, if configured, out of chat commands: see
 * {@link Protection}. Switching the module off lifts every restriction.
 */
public final class ProtectionModule implements GigaModule, Listener {

    /** The file that holds the settings, under {@value #SECTION}, beside the filters. */
    private static final String FILE = "filters.yml";
    private static final String SECTION = "protection";
    private static final double VERSION = 1.0;

    private final Plugin plugin;
    private final Protection protection;
    private boolean listening;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the shared services
     */
    public ProtectionModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.protection = plugin.protection();
    }

    @Override
    public @NotNull String id() {
        return "protection";
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final Config config = configs.files().get(FILE, VERSION);
        final long newbieTime = Durations.millis(config, FILE, SECTION + ".newbie-time", "0");
        final Texts texts = configs.messageTexts();
        final Protection.Settings loaded = new Protection.Settings(
                config.boolOr(SECTION + ".move-before-chat", true),
                newbieTime,
                lower(config.strListOr(SECTION + ".blocked-commands", List.of())),
                lower(config.strListOr(SECTION + ".allowed-commands", List.of())),
                texts.component("protection.must-move"),
                texts.text("protection.newbie", key -> key.equals("minutes")
                        ? (minutes, value) -> value.number(minutes)
                        : null)
        );
        return () -> {
            this.protection.update(loaded);
            if (!this.listening) {
                Bukkit.getPluginManager().registerEvents(this, this.plugin);
                this.listening = true;
            }
        };
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(this);
        this.listening = false;
        this.protection.update(null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private void onJoin(PlayerJoinEvent event) {
        this.protection.joined(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onMove(PlayerMoveEvent event) {
        // Most moves come from players who may already write: one set lookup, then nothing.
        if (!this.protection.waitsForMove(event.getPlayer().getUniqueId())) return;
        final Location from = event.getFrom();
        final Location to = event.getTo();
        // Turning the head does not count: a bot can do that standing still.
        if (from.getBlockX() != to.getBlockX() || from.getBlockZ() != to.getBlockZ()) {
            this.protection.moved(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    private void onQuit(PlayerQuitEvent event) {
        this.protection.left(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    private void onCommand(PlayerCommandPreprocessEvent event) {
        final Protection.Settings settings = this.protection.settings();
        if (settings == null || settings.blockedCommands().isEmpty()) return;
        if (settings.allowsCommand(label(event.getMessage()))) return;

        final Component reason = this.protection.restriction(event.getPlayer());
        if (reason == null) return;
        event.setCancelled(true);
        event.getPlayer().sendMessage(reason);
    }

    /** "/minecraft:msg Steve hi" is "msg". */
    private static String label(String message) {
        final int space = message.indexOf(' ');
        String label = message.substring(1, space < 0 ? message.length() : space).toLowerCase(Locale.ROOT);
        final int colon = label.indexOf(':');
        if (colon >= 0) label = label.substring(colon + 1);
        return label;
    }

    private static Set<String> lower(List<String> names) {
        final Set<String> lower = new HashSet<>();
        for (final String name : names) lower.add(name.trim().toLowerCase(Locale.ROOT));
        return lower;
    }
}
