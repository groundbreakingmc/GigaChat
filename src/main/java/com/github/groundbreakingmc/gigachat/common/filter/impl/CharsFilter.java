package com.github.groundbreakingmc.gigachat.common.filter.impl;

import com.github.groundbreakingmc.gigachat.common.filter.Filter;
import com.github.groundbreakingmc.gigachat.common.filter.Verdict;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Finds characters outside an allowed set, such as symbols that break the chat or imitate other
 * letters.
 */
public final class CharsFilter implements Filter {

    private final Set<Integer> allowed;
    private final @Nullable String replacement;

    /**
     * Creates the filter.
     *
     * @param allowed     every character a message may contain; spaces are always allowed
     * @param replacement put in place of each other character, or {@code null} to block the message
     */
    public CharsFilter(@NotNull String allowed, @Nullable String replacement) {
        this.allowed = (allowed + ' ').codePoints().boxed().collect(Collectors.toUnmodifiableSet());
        this.replacement = replacement;
    }

    @Override
    public @NotNull Verdict check(@NotNull Player sender, @NotNull String text) {
        StringBuilder corrected = null;
        for (int i = 0; i < text.length(); ) {
            final int codePoint = text.codePointAt(i);
            final int next = i + Character.charCount(codePoint);
            if (!this.allowed.contains(codePoint)) {
                if (this.replacement == null) return new Verdict.Block();
                if (corrected == null) corrected = new StringBuilder(text.length()).append(text, 0, i);
                corrected.append(this.replacement);
            } else if (corrected != null) {
                corrected.append(text, i, next);
            }
            i = next;
        }
        return corrected == null ? Verdict.PASS : new Verdict.Correct(corrected.toString());
    }
}
