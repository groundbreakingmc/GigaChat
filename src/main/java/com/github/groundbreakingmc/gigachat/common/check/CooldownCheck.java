package com.github.groundbreakingmc.gigachat.common.check;

import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.cooldown.Cooldown;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.UUID;

/**
 * Limits how often a player can send one kind of message: write to a channel, send a private message.
 *
 * <p>The time of a message is recorded when it passes this check, so a message that a later
 * check stops still starts the cooldown. That keeps a player from probing filters at full speed.
 * The times outlive a rejoin and, with a shared {@link CheckMemory}, a reload.
 */
public final class CooldownCheck implements MessageCheck {

    private final Duration length;
    private final String bypassPermission;
    private final Text<Long> message;
    private final Cooldown<UUID> cooldown;

    /**
     * Creates a cooldown with a memory of its own.
     *
     * @param cooldownMillis   the minimum time between two messages
     * @param bypassPermission players with this permission have no cooldown
     * @param message          the text shown while the cooldown lasts; its context is the remaining time in milliseconds
     */
    public CooldownCheck(long cooldownMillis, @NotNull String bypassPermission, @NotNull Text<Long> message) {
        this(cooldownMillis, bypassPermission, message, new CheckMemory());
    }

    /**
     * Creates a cooldown that keeps its times in a shared memory, under its bypass permission.
     *
     * @param cooldownMillis   the minimum time between two messages
     * @param bypassPermission players with this permission have no cooldown; also names the cooldown in the memory
     * @param message          the text shown while the cooldown lasts; its context is the remaining time in milliseconds
     * @param memory           where the time of each player's last message is kept
     */
    public CooldownCheck(long cooldownMillis, @NotNull String bypassPermission, @NotNull Text<Long> message,
                         @NotNull CheckMemory memory) {
        this.length = Duration.ofMillis(cooldownMillis);
        this.bypassPermission = bypassPermission;
        this.message = message;
        this.cooldown = memory.of("cooldown:" + bypassPermission, Cooldown::new);
    }

    @Override
    public @NotNull CheckResult check(@NotNull Player sender, @NotNull String text) {
        if (sender.hasPermission(this.bypassPermission)) return CheckResult.PASS;

        final Duration left = this.cooldown.use(sender.getUniqueId(), this.length);
        return left.isZero() ? CheckResult.PASS : new CheckResult.Deny(this.message.render(left.toMillis()));
    }

    /**
     * Returns how long a player must wait before the next message.
     *
     * @param player the player
     * @return the time left; zero if the player may write now
     */
    public @NotNull Duration remaining(@NotNull Player player) {
        if (player.hasPermission(this.bypassPermission)) return Duration.ZERO;
        return this.cooldown.left(player.getUniqueId(), this.length);
    }

    /** Drops the times whose cooldown is over, of every player. */
    @Override
    public void forget(@NotNull UUID playerId) {
        this.cooldown.removeExpired(this.length);
    }
}
