package com.github.groundbreakingmc.gigachat.common.player;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A player's data as storage holds it.
 *
 * @param chatIgnores    the players ignored in chat
 * @param privateIgnores the players ignored in private messages
 * @param flags          the on/off settings that are on
 * @param settings       the text settings that are set; the others are the server's default
 * @param spiedChannels  the channels the player spies on
 */
public record StoredPlayer(@NotNull Set<UUID> chatIgnores, @NotNull Set<UUID> privateIgnores,
                           @NotNull Set<PlayerFlag> flags, @NotNull Map<PlayerSetting, String> settings,
                           @NotNull Set<String> spiedChannels) {

    /** A player storage knows nothing about. */
    public static final StoredPlayer EMPTY = new StoredPlayer(Set.of(), Set.of(), Set.of(), Map.of(), Set.of());
}
