package com.github.groundbreakingmc.gigachat.common.player;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The {@link PlayerData} of online players. Thread-safe.
 *
 * <p>A player gets empty data when they join, and the saved data is added once storage returns
 * it, usually within milliseconds; what the player changes before that stays as they left it.
 * Data goes away at {@link EventPriority#MONITOR} of the quit, so modules handling the quit
 * earlier still see it. Data is tied to joining and leaving only: a second login with the same
 * UUID kicks the online player before it joins, so the two never share an entry.
 */
public final class PlayerDataStore implements Listener {

    private final Logger logger;
    private final PlayerStorage storage;
    private final Map<UUID, PlayerData> online = new ConcurrentHashMap<>();

    /**
     * Creates a store.
     *
     * @param logger  where storage errors go
     * @param storage where data is read from and saved to
     */
    public PlayerDataStore(@NotNull Logger logger, @NotNull PlayerStorage storage) {
        this.logger = logger;
        this.storage = storage;
    }

    /**
     * Starts tracking players, including those already online after a plugin reload.
     *
     * @param plugin the plugin that owns the listener
     */
    public void start(@NotNull Plugin plugin) {
        for (final Player player : Bukkit.getOnlinePlayers()) {
            this.online.put(player.getUniqueId(), this.loadLater(player.getUniqueId()));
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Stops tracking players and drops their data. Saving is done as changes happen.
     */
    public void stop() {
        HandlerList.unregisterAll(this);
        this.online.clear();
    }

    /**
     * Returns the data of an online player.
     *
     * <p>A chat thread may still handle a message of a player who has just left; that player gets
     * empty data that is not kept. Callers stay free of null checks.
     *
     * @param player an online player
     * @return the player's data, never {@code null}
     */
    public @NotNull PlayerData get(@NotNull Player player) {
        final UUID playerId = player.getUniqueId();
        // A plain read first: it is the usual case, and computeIfAbsent would build a lambda every call.
        final PlayerData data = this.online.get(playerId);
        if (data != null) return data;
        if (!player.isOnline()) return new PlayerData(playerId, this.storage);
        return this.online.computeIfAbsent(playerId, id -> new PlayerData(id, this.storage));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    private void onJoin(PlayerJoinEvent event) {
        final UUID playerId = event.getPlayer().getUniqueId();
        this.online.put(playerId, this.loadLater(playerId));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private void onQuit(PlayerQuitEvent event) {
        this.online.remove(event.getPlayer().getUniqueId());
    }

    /** Empty data that gets the saved data added once storage returns it. */
    private PlayerData loadLater(UUID playerId) {
        final PlayerData data = new PlayerData(playerId, this.storage);
        this.storage.load(playerId).whenComplete((stored, error) -> {
            if (error != null) {
                this.logger.log(Level.SEVERE, "Could not load the data of " + playerId, error);
            } else {
                data.merge(stored);
            }
        });
        return data;
    }
}
