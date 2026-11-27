package com.github.groundbreakingmc.gigachat.common.filter;

import org.jetbrains.annotations.NotNull;

/**
 * What a {@link Filter} found.
 */
public sealed interface Verdict {

    /** Nothing found. */
    Verdict PASS = new Pass();

    /** Nothing found. */
    record Pass() implements Verdict {
    }

    /**
     * Something found and corrected; the message may go on with the new text.
     *
     * @param text the corrected text
     */
    record Correct(@NotNull String text) implements Verdict {
    }

    /** Something found that cannot be corrected; the message must not be sent. */
    record Block() implements Verdict {
    }
}
