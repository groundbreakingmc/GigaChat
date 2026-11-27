package com.github.groundbreakingmc.gigachat.common.format;

import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Which format a player sees messages in: the one given to them, or the one they chose while they
 * may use it.
 */
public final class FormatChoice {

    private final PlayerDataStore players;

    /**
     * Creates the lookup.
     *
     * @param players where each player's choice is kept
     */
    public FormatChoice(@NotNull PlayerDataStore players) {
        this.players = players;
    }

    /**
     * Returns the permission that unlocks a format.
     *
     * @param format the format name
     * @return {@code gigachat.format.<name>}; {@code default} needs none
     */
    public static @NotNull String permission(@NotNull String format) {
        return "gigachat.format." + format;
    }

    /**
     * Tells whether a player may use a format.
     *
     * @param player the player
     * @param format the format name
     * @return {@code true} for {@code default} and for formats the player has the permission of
     */
    public static boolean mayUse(@NotNull Player player, @NotNull String format) {
        return format.equals(FormatBook.DEFAULT) || player.hasPermission(permission(format));
    }

    /**
     * Returns the format a viewer sees messages in.
     *
     * @param viewer the player, or {@code null} for the console
     * @return the result of {@link #current}; a format removed from {@code formats.yml} falls back
     * to the default in {@link FormatSelector#get}
     */
    public @Nullable String of(@Nullable Player viewer) {
        if (viewer == null) return null;
        return current(viewer, this.players.get(viewer));
    }

    /**
     * Returns the format a player sees messages in.
     *
     * @param player the player
     * @param data   the player's data
     * @return the given format, or the chosen one while the player may use it, otherwise
     * {@code null} for the default
     */
    public static @Nullable String current(@NotNull Player player, @NotNull PlayerData data) {
        final String chosen = data.get(PlayerSetting.FORMAT);
        if (chosen == null) return null;
        return data.has(PlayerFlag.FORMAT_GIVEN) || mayUse(player, chosen) ? chosen : null;
    }
}
