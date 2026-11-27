package com.github.groundbreakingmc.gigachat.common.filter.impl;

import com.github.groundbreakingmc.gigachat.common.filter.Filter;
import com.github.groundbreakingmc.gigachat.common.filter.Verdict;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * Finds messages written mostly in capital letters.
 */
public final class CapsFilter implements Filter {

    private final int maxPercent;
    private final int minLetters;
    private final boolean lowercase;

    /**
     * Creates the filter.
     *
     * @param maxPercent the largest share of capitals among the letters, in percent
     * @param minLetters messages with fewer letters are never judged, so "OK" or "GG" pass
     * @param lowercase  {@code true} to send such messages in lowercase, {@code false} to block them
     */
    public CapsFilter(int maxPercent, int minLetters, boolean lowercase) {
        this.maxPercent = maxPercent;
        this.minLetters = minLetters;
        this.lowercase = lowercase;
    }

    @Override
    public @NotNull Verdict check(@NotNull Player sender, @NotNull String text) {
        int letters = 0;
        int capitals = 0;
        for (int i = 0; i < text.length(); ) {
            final int codePoint = text.codePointAt(i);
            if (Character.isLetter(codePoint)) {
                letters++;
                if (Character.isUpperCase(codePoint)) capitals++;
            }
            i += Character.charCount(codePoint);
        }
        if (letters < this.minLetters || capitals * 100 <= letters * this.maxPercent) return Verdict.PASS;
        return this.lowercase ? new Verdict.Correct(text.toLowerCase(Locale.ROOT)) : new Verdict.Block();
    }
}
