package com.github.groundbreakingmc.gigachat.common.player;

import org.jetbrains.annotations.NotNull;

/**
 * An on/off setting of a player. Each one is a column of the players table.
 */
public enum PlayerFlag {

    /** Reads other players' private messages. */
    SOCIAL_SPY("social_spy"),
    /** Does not receive announcements. */
    HIDE_ANNOUNCEMENTS("hide_announcements"),
    /** Does not receive public chat. */
    HIDE_CHAT("hide_chat"),
    /** Does not accept private messages. */
    HIDE_PRIVATE_MESSAGES("hide_private_messages"),
    /** Gets no sound or action bar when mentioned. */
    HIDE_MENTIONS("hide_mentions"),
    /**
     * The chosen format was given by someone who may choose formats for others, so the player sees
     * it without its permission until they choose another one.
     */
    FORMAT_GIVEN("format_given");

    private final String column;

    PlayerFlag(String column) {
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
