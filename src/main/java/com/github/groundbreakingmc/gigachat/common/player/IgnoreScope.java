package com.github.groundbreakingmc.gigachat.common.player;

import org.jetbrains.annotations.NotNull;

/**
 * Where an ignore list applies.
 */
public enum IgnoreScope {

    /** Public chat. */
    CHAT("chat"),
    /** Private messages. */
    PRIVATE("private");

    private final String key;

    IgnoreScope(String key) {
        this.key = key;
    }

    /**
     * Returns the name stored in the database.
     *
     * @return a short lowercase name
     */
    public @NotNull String key() {
        return this.key;
    }
}
