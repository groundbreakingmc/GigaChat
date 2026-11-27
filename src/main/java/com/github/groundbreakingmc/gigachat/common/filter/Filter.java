package com.github.groundbreakingmc.gigachat.common.filter;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Finds one kind of unwanted content in a message: too many capitals, spam, advertising.
 *
 * <p>A filter only judges the text. Bypass permissions, notices, sounds, violation counts and
 * punishments are handled the same way for every filter by {@link FilterCheck}.
 */
public interface Filter {

    /**
     * Judges a message.
     *
     * @param sender the player who wrote it
     * @param text   the message as it stands after the previous checks
     * @return {@link Verdict#PASS}, the corrected text, or a block
     */
    @NotNull Verdict check(@NotNull Player sender, @NotNull String text);

    /**
     * Releases whatever the filter keeps for a player who left.
     *
     * @param playerId the player who left
     */
    default void forget(@NotNull UUID playerId) {
    }
}
