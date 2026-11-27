package com.github.groundbreakingmc.gigachat.common.player;

import com.github.groundbreakingmc.gigachat.common.config.Sounds;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Plays notification sounds the way each player set them: their own sound, none, or the server's.
 */
public final class NotificationSounds {

    /** The value of a sound a player turned off. */
    public static final String OFF = "off";

    private final PlayerDataStore players;

    /**
     * Creates the player.
     *
     * @param players where each player's sounds are kept
     */
    public NotificationSounds(@NotNull PlayerDataStore players) {
        this.players = players;
    }

    /**
     * Plays a notification to a player.
     *
     * @param player        the player to notify
     * @param setting       which notification, such as {@link PlayerSetting#MENTION_SOUND}
     * @param serverDefault the server's sound for it, or {@code null} for none
     */
    public void play(@NotNull Player player, @NotNull PlayerSetting setting, @Nullable Sound serverDefault) {
        final Sound sound = this.resolve(player, setting, serverDefault);
        if (sound != null) player.playSound(sound);
    }

    /**
     * Returns the sound a player hears for a notification.
     *
     * @param player        the player
     * @param setting       which notification
     * @param serverDefault the server's sound for it, or {@code null} for none
     * @return the sound, or {@code null} for silence
     */
    public @Nullable Sound resolve(@NotNull Player player, @NotNull PlayerSetting setting, @Nullable Sound serverDefault) {
        final String own = this.players.get(player).get(setting);
        if (own == null) return serverDefault;
        if (own.equals(OFF)) return null;
        // A value that no longer parses falls back to the server's sound instead of silence.
        final Sound sound = Sounds.parseOrNull(own);
        return sound != null ? sound : serverDefault;
    }
}
