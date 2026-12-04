package com.github.groundbreakingmc.gigachat.common.player;

import com.github.groundbreakingmc.mylib.utils.sound.Sounds;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Plays notification sounds the way each player set them: their own sound, none, or the server's.
 */
public final class NotificationSounds {

    /** The value of a sound a player turned off. */
    public static final String OFF = "off";

    private final PlayerDataStore players;
    /** The server's sound of each notification, set by the module that sends it while it runs. */
    private final Map<PlayerSetting, Sound> serverSounds = new ConcurrentHashMap<>();

    /**
     * Creates the player.
     *
     * @param players where each player's sounds are kept
     */
    public NotificationSounds(@NotNull PlayerDataStore players) {
        this.players = players;
    }

    /**
     * Sets the server's sound of a notification, heard by players who did not choose their own.
     *
     * @param setting which notification, such as {@link PlayerSetting#MENTION_SOUND}
     * @param sound   the sound, or {@code null} for none, such as while its module is off
     */
    public void serverSound(@NotNull PlayerSetting setting, @Nullable Sound sound) {
        if (sound == null) this.serverSounds.remove(setting);
        else this.serverSounds.put(setting, sound);
    }

    /**
     * Plays a notification to a player.
     *
     * @param player  the player to notify
     * @param setting which notification, such as {@link PlayerSetting#MENTION_SOUND}
     */
    public void play(@NotNull Player player, @NotNull PlayerSetting setting) {
        final Sound sound = this.resolve(player, setting);
        if (sound != null) player.playSound(sound);
    }

    /**
     * Returns the sound a player hears for a notification.
     *
     * @param player  the player
     * @param setting which notification
     * @return their own sound, else the server's; {@code null} for silence
     */
    public @Nullable Sound resolve(@NotNull Player player, @NotNull PlayerSetting setting) {
        final Sound serverDefault = this.serverSounds.get(setting);
        final String own = this.players.get(player).get(setting);
        if (own == null) return serverDefault;
        if (own.equals(OFF)) return null;
        // A value that no longer parses falls back to the server's sound instead of silence.
        final Sound sound = Sounds.parse(own);
        return sound != null ? sound : serverDefault;
    }
}
