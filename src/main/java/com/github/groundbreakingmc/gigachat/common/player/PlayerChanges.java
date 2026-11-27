package com.github.groundbreakingmc.gigachat.common.player;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Receives every change of a player's data as it happens, so storage can save it at once.
 * Called on the thread that made the change; implementations hand the work off.
 */
public interface PlayerChanges {

    /** Discards every change, for data that is not saved. */
    PlayerChanges NONE = new PlayerChanges() {
        @Override
        public void ignoreChanged(@NotNull UUID owner, @NotNull IgnoreScope scope, @NotNull UUID target, boolean ignored) {
        }

        @Override
        public void flagChanged(@NotNull UUID owner, @NotNull PlayerFlag flag, boolean enabled) {
        }

        @Override
        public void settingChanged(@NotNull UUID owner, @NotNull PlayerSetting setting, @Nullable String value) {
        }

        @Override
        public void spyChanged(@NotNull UUID owner, @NotNull String channel, boolean spying) {
        }
    };

    /**
     * A player started or stopped ignoring another.
     *
     * @param owner   the player whose list changed
     * @param scope   which list
     * @param target  the player added or removed
     * @param ignored {@code true} if added
     */
    void ignoreChanged(@NotNull UUID owner, @NotNull IgnoreScope scope, @NotNull UUID target, boolean ignored);

    /**
     * A player turned a setting on or off.
     *
     * @param owner   the player
     * @param flag    the setting
     * @param enabled the new state
     */
    void flagChanged(@NotNull UUID owner, @NotNull PlayerFlag flag, boolean enabled);

    /**
     * A player's text setting changed.
     *
     * @param owner   the player
     * @param setting the setting
     * @param value   the new value, or {@code null} for the server's default
     */
    void settingChanged(@NotNull UUID owner, @NotNull PlayerSetting setting, @Nullable String value);

    /**
     * A player started or stopped spying on a channel.
     *
     * @param owner   the player
     * @param channel the channel id
     * @param spying  {@code true} if started
     */
    void spyChanged(@NotNull UUID owner, @NotNull String channel, boolean spying);
}
