package com.github.groundbreakingmc.gigachat.common.filter.impl;

import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Maps characters that are written in place of each other to one: capitals to small letters,
 * Latin and Cyrillic look-alikes such as {@code а} and {@code a}, and configured stand-ins such as
 * {@code 0} for {@code o}.
 *
 * <p>Every character maps to exactly one, so a position in the mapped text is the same position
 * in the original: a match found in the mapped text is censored in the original as it is. Text is
 * mapped while a pattern reads it, through {@link #view}, so no mapped copy is made.
 */
public final class Normalizer {

    /** Characters below this, which cover Latin and Cyrillic, are mapped through a table. */
    private static final int TABLE_SIZE = 0x500;
    /** Cyrillic letters and the Latin letters they look like, both small. */
    private static final String LOOKALIKES_FROM = "аесорухкё";
    private static final String LOOKALIKES_TO = "aecopyxke";

    private final char[] table = new char[TABLE_SIZE];

    /**
     * Builds the mapping.
     *
     * @param lookalikes {@code true} to treat Latin and Cyrillic letters that look alike as one
     * @param extra      more characters to treat as another, applied last; keys and values are
     *                   lowercased, so {@code O} and {@code o} behave alike
     */
    public Normalizer(boolean lookalikes, @NotNull Map<Character, Character> extra) {
        for (int c = 0; c < TABLE_SIZE; c++) {
            this.table[c] = Character.toLowerCase((char) c);
        }
        if (lookalikes) {
            for (int i = 0; i < LOOKALIKES_FROM.length(); i++) {
                this.table[LOOKALIKES_FROM.charAt(i)] = LOOKALIKES_TO.charAt(i);
            }
        }
        for (final Map.Entry<Character, Character> entry : extra.entrySet()) {
            final char from = Character.toLowerCase(entry.getKey());
            if (from < TABLE_SIZE) this.table[from] = Character.toLowerCase(entry.getValue());
        }
        // Follow each chain to its end once, here, so mapping a character stays one lookup:
        // 'У' -> 'у' -> 'y'. A few steps cover every chain; a configured circle simply stops.
        for (int c = 0; c < TABLE_SIZE; c++) {
            char to = this.table[c];
            for (int step = 0; step < 4 && to < TABLE_SIZE && this.table[to] != to; step++) {
                to = this.table[to];
            }
            this.table[c] = to;
        }
    }

    /**
     * Maps one character.
     *
     * @param c the character
     * @return the character it stands for
     */
    public char map(char c) {
        return c < TABLE_SIZE ? this.table[c] : Character.toLowerCase(c);
    }

    /**
     * Maps a whole string, for building patterns at load time.
     *
     * @param text the string
     * @return the mapped copy
     */
    public @NotNull String normalize(@NotNull String text) {
        final char[] chars = text.toCharArray();
        for (int i = 0; i < chars.length; i++) chars[i] = this.map(chars[i]);
        return new String(chars);
    }

    /**
     * Returns the text as a pattern should see it, mapped while read.
     *
     * @param text the original text
     * @return a view of the same length, whose positions are the original's
     */
    public @NotNull CharSequence view(@NotNull CharSequence text) {
        return new View(text, 0, text.length());
    }

    private final class View implements CharSequence {

        private final CharSequence text;
        private final int start;
        private final int end;

        private View(CharSequence text, int start, int end) {
            this.text = text;
            this.start = start;
            this.end = end;
        }

        @Override
        public int length() {
            return this.end - this.start;
        }

        @Override
        public char charAt(int index) {
            return Normalizer.this.map(this.text.charAt(this.start + index));
        }

        @Override
        public @NotNull CharSequence subSequence(int start, int end) {
            return new View(this.text, this.start + start, this.start + end);
        }

        @Override
        public @NotNull String toString() {
            final StringBuilder mapped = new StringBuilder(this.length());
            for (int i = 0; i < this.length(); i++) mapped.append(this.charAt(i));
            return mapped.toString();
        }
    }
}
