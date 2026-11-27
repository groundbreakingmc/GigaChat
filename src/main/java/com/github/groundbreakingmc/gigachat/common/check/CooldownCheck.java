package com.github.groundbreakingmc.gigachat.common.check;

import com.github.groundbreakingmc.gikymessage.Text;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;

/**
 * Limits how often a player can send one kind of message: write to a channel, send a private message.
 *
 * <p>The time of a message is recorded when it passes this check, so a message that a later
 * check stops still starts the cooldown. That keeps a player from probing filters at full speed.
 * The times outlive a rejoin and, with a shared {@link CheckMemory}, a reload.
 */
public final class CooldownCheck implements MessageCheck {

    private final long cooldownMillis;
    private final String bypassPermission;
    private final Text<Long> message;
    private final Map<UUID, Long> lastMessage;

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
        this.cooldownMillis = cooldownMillis;
        this.bypassPermission = bypassPermission;
        this.message = message;
        this.lastMessage = memory.of("cooldown:" + bypassPermission);
    }

    @Override
    public @NotNull CheckResult check(@NotNull Player sender, @NotNull String text) {
        if (sender.hasPermission(this.bypassPermission)) return CheckResult.PASS;

        final long now = System.currentTimeMillis();
        final Long last = this.lastMessage.get(sender.getUniqueId());
        if (last != null) {
            final long remaining = last + this.cooldownMillis - now;
            if (remaining > 0) return new CheckResult.Deny(this.message.render(remaining));
        }

        this.lastMessage.put(sender.getUniqueId(), now);
        return CheckResult.PASS;
    }

    /** Drops the times whose cooldown is over, of every player. */
    @Override
    public void forget(@NotNull UUID playerId) {
        final long now = System.currentTimeMillis();
        this.lastMessage.values().removeIf(last -> last + this.cooldownMillis <= now);
    }
}
