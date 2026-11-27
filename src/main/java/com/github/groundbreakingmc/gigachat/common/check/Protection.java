package com.github.groundbreakingmc.gigachat.common.check;

import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps bots and brand-new players out of chat: a player must move after joining, and must have
 * played for some minutes, before writing. Shared by chat and private messages; the protection
 * module fills in the settings and tells who has moved. While the module is off, nothing is
 * restricted.
 */
public final class Protection {

    /** Players with it are never restricted. */
    public static final String BYPASS_PERMISSION = "gigachat.bypass.protection";
    /** Players with it may write without the play time of new players, but still have to move. */
    public static final String NEWBIE_BYPASS_PERMISSION = "gigachat.bypass.newbie";

    private final Set<UUID> notMoved = ConcurrentHashMap.newKeySet();
    /**
     * The moment from which each online player's total play time counts, in epoch milliseconds:
     * the join time minus the time played before. Read off the main thread, where the server's
     * statistics may not be read.
     */
    private final Map<UUID, Long> playStart = new ConcurrentHashMap<>();
    private volatile @Nullable Settings settings;

    /**
     * Applies new settings, or turns the protection off.
     *
     * @param settings the settings, or {@code null} to restrict nobody
     */
    public void update(@Nullable Settings settings) {
        this.settings = settings;
        if (settings == null || !settings.moveBeforeChat()) this.notMoved.clear();
    }

    /**
     * Returns the current settings.
     *
     * @return the settings, or {@code null} while the protection is off
     */
    public @Nullable Settings settings() {
        return this.settings;
    }

    /**
     * Notes a player who joined: how long they played before, and that they have not moved yet.
     * Runs on the player's thread, where their statistics may be read.
     *
     * @param player the player
     */
    public void joined(@NotNull Player player) {
        this.playStart.put(player.getUniqueId(), System.currentTimeMillis() - playedMillis(player));
        final Settings settings = this.settings;
        if (settings != null && settings.moveBeforeChat() && !player.hasPermission(BYPASS_PERMISSION)) {
            this.notMoved.add(player.getUniqueId());
        }
    }

    /**
     * Tells whether a player still has to move.
     *
     * @param playerId the player
     * @return {@code true} until the player moved after joining
     */
    public boolean waitsForMove(@NotNull UUID playerId) {
        return !this.notMoved.isEmpty() && this.notMoved.contains(playerId);
    }

    /**
     * Records that a player moved.
     *
     * @param playerId the player
     */
    public void moved(@NotNull UUID playerId) {
        this.notMoved.remove(playerId);
    }

    /**
     * Forgets a player who left.
     *
     * @param playerId the player
     */
    public void left(@NotNull UUID playerId) {
        this.notMoved.remove(playerId);
        this.playStart.remove(playerId);
    }

    /**
     * Tells why a player may not write yet.
     *
     * @param player the player
     * @return the reason to show, or {@code null} if the player may write
     */
    public @Nullable Component restriction(@NotNull Player player) {
        final Settings settings = this.settings;
        if (settings == null) return null;
        if (this.waitsForMove(player.getUniqueId())) return settings.mustMove();
        if (settings.newbieMillis() > 0) {
            final Long start = this.playStart.get(player.getUniqueId());
            // Players who were online before the plugin started have no noted start.
            final long playedMillis = start != null ? System.currentTimeMillis() - start : playedMillis(player);
            final long leftMillis = settings.newbieMillis() - playedMillis;
            if (leftMillis > 0 && !player.hasPermission(BYPASS_PERMISSION)
                    && !player.hasPermission(NEWBIE_BYPASS_PERMISSION)) {
                // Rounded up: a player with 30 seconds left reads "1 minute", not "0".
                return settings.newbie().render((leftMillis + 59_999L) / 60_000L);
            }
        }
        return null;
    }

    /** The player's total play time from the server's statistics; the statistic counts ticks. */
    private static long playedMillis(Player player) {
        return player.getStatistic(Statistic.PLAY_ONE_MINUTE) * 50L;
    }

    /**
     * Returns the protection as a message check, to run before every other check.
     *
     * @return a check that stops messages of restricted players
     */
    public @NotNull MessageCheck check() {
        return (sender, text) -> {
            final Component reason = this.restriction(sender);
            return reason == null ? CheckResult.PASS : new CheckResult.Deny(reason);
        };
    }

    /**
     * The protection's settings.
     *
     * @param moveBeforeChat  whether a player must move after joining before writing
     * @param newbieMillis    how long a player must have played before writing, in milliseconds; 0 for none
     * @param blockedCommands commands restricted players may not use; {@code *} for all
     * @param allowedCommands commands always allowed, with {@code *}
     * @param mustMove        shown to a player who has not moved yet
     * @param newbie          shown to a new player; its context is the minutes left
     */
    public record Settings(boolean moveBeforeChat, long newbieMillis, Set<String> blockedCommands,
                           Set<String> allowedCommands, Component mustMove, Text<Long> newbie) {

        /**
         * Tells whether a restricted player may run a command.
         *
         * @param label the command name without the slash or a namespace
         * @return {@code false} if the command is blocked
         */
        public boolean allowsCommand(@NotNull String label) {
            if (this.allowedCommands.contains(label)) return true;
            return !this.blockedCommands.contains("*") && !this.blockedCommands.contains(label);
        }

        /**
         * Creates the settings.
         */
        public Settings {
            blockedCommands = Set.copyOf(blockedCommands);
            allowedCommands = Set.copyOf(allowedCommands);
        }
    }
}
