package com.github.groundbreakingmc.gigachat.common.player;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Where player data lives between sessions.
 */
public interface PlayerStorage extends PlayerChanges {

    /**
     * Reads a player's data.
     *
     * @param playerId the player
     * @return completes with the data, {@link StoredPlayer#EMPTY} for a new player, or
     * exceptionally if storage failed
     */
    @NotNull CompletableFuture<StoredPlayer> load(@NotNull UUID playerId);

    /**
     * Finishes pending writes and releases the connection.
     */
    void close();
}
