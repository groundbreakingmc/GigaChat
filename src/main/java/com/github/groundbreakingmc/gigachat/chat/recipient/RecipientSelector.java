package com.github.groundbreakingmc.gigachat.chat.recipient;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Chooses who receives a message of a channel.
 *
 * <p>Called from the chat thread. Positions of other players are read directly: on Folia they
 * may be a tick old, which does not matter for chat.
 */
public interface RecipientSelector {

    /**
     * Returns the players who receive a message, the sender included.
     *
     * @param sender the player who wrote the message
     * @return the recipients; the list is not modified afterwards
     */
    @NotNull List<Player> select(@NotNull Player sender);

    /**
     * Parses the {@code range} of a channel: a radius in blocks, {@code world}, {@code server} or
     * {@code network}, which on this server is the same as {@code server}.
     *
     * @param range the value from the channel file
     * @return the selector for that range
     * @throws IllegalArgumentException if the value is none of these
     */
    static @NotNull RecipientSelector parse(@NotNull String range) {
        return switch (range.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "server", "network" -> new ServerSelector();
            case "world" -> new WorldSelector();
            default -> {
                final int radius;
                try {
                    radius = Integer.parseInt(range.trim());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("range must be a radius in blocks, 'world', 'server' or 'network', got '" + range + "'");
                }
                if (radius <= 0) throw new IllegalArgumentException("range must be positive, got " + radius);
                yield new RadiusSelector(radius);
            }
        };
    }
}
