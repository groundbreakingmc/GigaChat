package com.github.groundbreakingmc.gigachat.common.config;

import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.config.exception.ConfigException;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Reads sounds written as {@code key;volume;pitch}, for example
 * {@code block.note_block.pling;1.0;1.2}. Volume and pitch are optional; an empty value turns the
 * sound off.
 */
public final class Sounds {

    private Sounds() {
    }

    /**
     * Reads a sound.
     *
     * @param config the file or section
     * @param path   where the sound is
     * @return the sound, or {@code null} when it is off or missing
     * @throws ConfigException if the value is malformed
     */
    public static @Nullable Sound read(@NotNull Config config, @NotNull String path) {
        final String raw = config.strOr(path, "");
        if (raw.isBlank()) return null;
        final Sound sound = parseOrNull(raw);
        if (sound == null) {
            throw config.error(path, "must be key;volume;pitch such as block.note_block.pling;1.0;1.0, got '" + raw + "'");
        }
        return sound;
    }

    /**
     * Parses a sound a player typed.
     *
     * @param raw the value
     * @return the sound, or {@code null} if the value is malformed
     */
    public static @Nullable Sound parseOrNull(@NotNull String raw) {
        final String[] parts = raw.trim().split(";");
        if (parts.length == 0 || parts.length > 3) return null;
        try {
            final Key key = Key.key(parts[0].trim().toLowerCase(Locale.ROOT));
            final float volume = parts.length > 1 ? Float.parseFloat(parts[1].trim()) : 1.0f;
            final float pitch = parts.length > 2 ? Float.parseFloat(parts[2].trim()) : 1.0f;
            if (!Float.isFinite(volume) || !Float.isFinite(pitch) || volume < 0 || pitch < 0) return null;
            return Sound.sound(key, Sound.Source.MASTER, volume, pitch);
        } catch (InvalidKeyException | NumberFormatException e) {
            return null;
        }
    }
}
