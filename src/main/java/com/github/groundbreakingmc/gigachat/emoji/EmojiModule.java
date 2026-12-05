package com.github.groundbreakingmc.gigachat.emoji;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.emoji.Emojis;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Offers each player the emoji codes they may use in the chat box's completion, so typing
 * {@code :he} suggests {@code :heart:}. The codes themselves are replaced by the chat and private
 * message checks; with this module off, {@code emojis.yml} is not used at all.
 */
public final class EmojiModule implements GigaModule, Listener {

    private final Plugin plugin;
    private volatile Emojis emojis = Emojis.NONE;
    private boolean listening;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the shared services
     */
    public EmojiModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        // emojis: the codes a player may use, in file order.
        plugin.placeholders().addList(this, "emojis", player -> this.emojis.codesFor(player));
    }

    @Override
    public @NotNull String id() {
        return "emojis";
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final Emojis loaded = configs.emojis();
        return () -> {
            this.emojis = loaded;
            for (final Player player : Bukkit.getOnlinePlayers()) {
                player.setCustomChatCompletions(loaded.codesFor(player));
            }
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
        this.emojis = Emojis.NONE;
        for (final Player player : Bukkit.getOnlinePlayers()) {
            player.setCustomChatCompletions(List.of());
        }
    }

    @EventHandler
    private void onJoin(PlayerJoinEvent event) {
        event.getPlayer().setCustomChatCompletions(this.emojis.codesFor(event.getPlayer()));
    }
}
