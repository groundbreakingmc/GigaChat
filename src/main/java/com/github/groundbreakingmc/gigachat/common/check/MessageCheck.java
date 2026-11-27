package com.github.groundbreakingmc.gigachat.common.check;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One rule a message must pass before it is sent: a cooldown, a filter. The same checks serve
 * chat channels and private messages.
 *
 * <p>Checks run in the order they are listed, each on the text the previous one left. They are
 * called from the chat thread or a command, so any state they keep must be thread-safe.
 */
public interface MessageCheck {

    /**
     * Decides what happens to the message.
     *
     * @param sender the player who wrote the message
     * @param text   the message as it stands after the previous checks
     * @return the decision; {@link CheckResult#PASS} when the check has nothing to say
     */
    @NotNull CheckResult check(@NotNull Player sender, @NotNull String text);

    /**
     * Called when a player leaves the server: releases what the check no longer needs. A check
     * that limits players over time keeps what still counts, so leaving does not reset it.
     *
     * @param playerId the player who left
     */
    default void forget(@NotNull UUID playerId) {
    }
}
