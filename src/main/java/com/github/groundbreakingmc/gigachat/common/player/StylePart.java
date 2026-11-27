package com.github.groundbreakingmc.gigachat.common.player;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One of the three parts of a message look. Each part is a setting of its own, so a player who
 * sets one part keeps the others of their group.
 */
public enum StylePart {

    /** One color or a gradient of colors, such as {@code gold} or {@code #ff5555-#5555ff}. */
    COLOR("color", PlayerSetting.MESSAGE_COLOR),
    /** Decoration words, such as {@code bold italic}. */
    DECORATIONS("style", PlayerSetting.MESSAGE_DECORATIONS),
    /** One text shadow or a gradient of shadows, such as {@code $#000000:80} or {@code $#000000-#333333}. */
    SHADOW("shadow", PlayerSetting.MESSAGE_SHADOW);

    private final String key;
    private final PlayerSetting setting;

    StylePart(String key, PlayerSetting setting) {
        this.key = key;
        this.setting = setting;
    }

    /**
     * Returns the part's name in commands, files and placeholders.
     *
     * @return {@code color}, {@code style} or {@code shadow}
     */
    public @NotNull String key() {
        return this.key;
    }

    /**
     * Returns the setting the part of a player is stored in.
     *
     * @return the setting
     */
    public @NotNull PlayerSetting setting() {
        return this.setting;
    }

    /**
     * Finds a part by its name.
     *
     * @param key {@code color}, {@code style} or {@code shadow}, in lowercase
     * @return the part, or {@code null} for any other name
     */
    public static @Nullable StylePart byKey(@NotNull String key) {
        for (final StylePart part : values()) {
            if (part.key.equals(key)) return part;
        }
        return null;
    }
}
