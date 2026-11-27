package com.github.groundbreakingmc.gigachat.common.player;

import org.jetbrains.annotations.NotNull;

/**
 * A text setting of a player. Each one is a column of the players table; {@code null} means the
 * server's default.
 */
public enum PlayerSetting {

    /** The format the player sees messages in. */
    FORMAT("format"),
    /** The channel messages without a channel symbol go to. */
    CHANNEL("channel"),
    /** The color of the player's messages: a color or a gradient, such as {@code gold} or {@code #ff5555-#5555ff}. */
    MESSAGE_COLOR("message_color"),
    /** The decorations of the player's messages as words, such as {@code bold italic}. */
    MESSAGE_DECORATIONS("message_decorations"),
    /** The text shadow of the player's messages: a shadow or a gradient, such as {@code $#000000:80}. */
    MESSAGE_SHADOW("message_shadow"),
    /** The sound of a received private message: {@code key;volume;pitch}, or {@code off}. */
    PRIVATE_MESSAGE_SOUND("pm_sound"),
    /** The sound of being mentioned in chat. */
    MENTION_SOUND("mention_sound"),
    /** The sound of a broadcast. */
    BROADCAST_SOUND("broadcast_sound");

    /** The longest value a column holds. */
    public static final int MAX_LENGTH = 128;

    private final String column;

    PlayerSetting(String column) {
        this.column = column;
    }

    /**
     * Returns the column name in the players table.
     *
     * @return a lowercase SQL identifier
     */
    public @NotNull String column() {
        return this.column;
    }
}
