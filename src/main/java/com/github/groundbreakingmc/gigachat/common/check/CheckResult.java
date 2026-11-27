package com.github.groundbreakingmc.gigachat.common.check;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What a {@link MessageCheck} decided about a message.
 */
public sealed interface CheckResult {

    /** The shared result of a check that has nothing to say. */
    CheckResult PASS = new Pass();

    /** Lets the message through unchanged. */
    record Pass() implements CheckResult {
    }

    /**
     * Lets the message through and shows the sender a notice.
     *
     * @param notice the text shown to the sender
     */
    record Notice(@NotNull Component notice) implements CheckResult {
    }

    /**
     * Replaces the message text, for example with a censored one.
     *
     * @param text   the new text
     * @param notice the text shown to the sender, or {@code null} to change the text silently
     */
    record Rewrite(@NotNull String text, @Nullable Component notice) implements CheckResult {
    }

    /**
     * Stops the message: nobody receives it.
     *
     * @param reason the text shown to the sender, or {@code null} to stop it silently
     */
    record Deny(@Nullable Component reason) implements CheckResult {
    }
}
