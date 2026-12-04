package com.github.groundbreakingmc.gigachat.common.check;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * The checks of one kind of message, in order. Immutable.
 */
public final class CheckChain {

    /** A chain without checks. */
    public static final CheckChain EMPTY = new CheckChain(List.of());

    private final List<MessageCheck> checks;

    /**
     * Creates a chain.
     *
     * @param checks the checks in the order they run
     */
    public CheckChain(@NotNull List<MessageCheck> checks) {
        this.checks = List.copyOf(checks);
    }

    /**
     * Runs every check. Notices and reasons are shown to the sender right away.
     *
     * @param sender the player who wrote the message
     * @param text   the message
     * @return the text to send, possibly changed by the checks, or {@code null} if a check stopped it
     */
    public @Nullable String run(@NotNull Player sender, @NotNull String text) {
        String current = text;
        for (final MessageCheck check : this.checks) {
            switch (check.check(sender, current)) {
                case CheckResult.Pass pass -> {
                }
                case CheckResult.Notice notice -> sender.sendMessage(notice.notice());
                case CheckResult.Rewrite rewrite -> {
                    current = rewrite.text();
                    if (rewrite.notice() != null) sender.sendMessage(rewrite.notice());
                }
                case CheckResult.Deny deny -> {
                    if (deny.reason() != null) sender.sendMessage(deny.reason());
                    return null;
                }
            }
        }
        return current;
    }

    /**
     * Returns how long a player must wait before the cooldown of this chain lets a message through.
     *
     * @param player the player
     * @return the time left; zero without a cooldown or once it is over
     */
    public @NotNull Duration cooldown(@NotNull Player player) {
        for (final MessageCheck check : this.checks) {
            if (check instanceof CooldownCheck cooldown) return cooldown.remaining(player);
        }
        return Duration.ZERO;
    }

    /**
     * Releases what the checks keep for a player who left.
     *
     * @param playerId the player who left
     */
    public void forget(@NotNull UUID playerId) {
        for (final MessageCheck check : this.checks) {
            check.forget(playerId);
        }
    }
}
