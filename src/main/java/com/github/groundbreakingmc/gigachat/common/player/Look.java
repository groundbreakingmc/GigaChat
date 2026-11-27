package com.github.groundbreakingmc.gigachat.common.player;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The three parts of a message look, each normalized as {@link StyleTokens} writes it, or
 * {@code null} when unset.
 *
 * @param color       a color or a color gradient, such as {@code gold} or {@code #ff5555-#5555ff}
 * @param decorations decoration words, such as {@code bold italic}
 * @param shadow      a shadow or a shadow gradient, such as {@code $#000000:80}
 */
public record Look(@Nullable String color, @Nullable String decorations, @Nullable String shadow) {

    /** A look with no part set. */
    public static final Look NONE = new Look(null, null, null);

    /**
     * Returns one part.
     *
     * @param part the part
     * @return its value, or {@code null} when unset
     */
    public @Nullable String get(@NotNull StylePart part) {
        return switch (part) {
            case COLOR -> this.color;
            case DECORATIONS -> this.decorations;
            case SHADOW -> this.shadow;
        };
    }

    /**
     * Returns this look with one part replaced.
     *
     * @param part  the part
     * @param value its new value, or {@code null} to unset it
     * @return the changed look
     */
    public @NotNull Look with(@NotNull StylePart part, @Nullable String value) {
        return switch (part) {
            case COLOR -> new Look(value, this.decorations, this.shadow);
            case DECORATIONS -> new Look(this.color, value, this.shadow);
            case SHADOW -> new Look(this.color, this.decorations, value);
        };
    }

    /**
     * Returns this look with another's parts added: its color and shadow replace these, its
     * decorations join these.
     *
     * @param added the parts to add; its unset parts leave these as they are
     * @return the combined look
     */
    public @NotNull Look plus(@NotNull Look added) {
        return new Look(
                added.color != null ? added.color : this.color,
                decorations(words(this.decorations), words(added.decorations), true),
                added.shadow != null ? added.shadow : this.shadow);
    }

    /**
     * Returns this look without some decorations.
     *
     * @param removed decoration words as {@link StyleTokens} writes them, such as {@code bold italic}
     * @return the look without them; its decorations are unset when none are left
     */
    public @NotNull Look minusDecorations(@NotNull String removed) {
        return new Look(this.color, decorations(words(this.decorations), words(removed), false), this.shadow);
    }

    /** The decorations of both, or those of the first not in the second, in the order {@link StyleTokens} keeps. */
    private static @Nullable String decorations(List<String> first, List<String> second, boolean union) {
        final StringBuilder words = new StringBuilder();
        for (final String decoration : StyleTokens.DECORATIONS) {
            final boolean kept = union
                    ? first.contains(decoration) || second.contains(decoration)
                    : first.contains(decoration) && !second.contains(decoration);
            if (!kept) continue;
            if (!words.isEmpty()) words.append(' ');
            words.append(decoration);
        }
        return words.isEmpty() ? null : words.toString();
    }

    private static List<String> words(@Nullable String decorations) {
        return decorations == null ? List.of() : StyleTokens.split(decorations);
    }

    /**
     * Tells whether no part is set.
     *
     * @return {@code true} if every part is {@code null}
     */
    public boolean isEmpty() {
        return this.color == null && this.decorations == null && this.shadow == null;
    }

    /**
     * Returns the set parts joined by spaces, as GikyMessage's {@code style:} and {@code /chatcolor} read them.
     *
     * @return such as {@code gold bold $#000000:80}; empty when no part is set
     */
    public @NotNull String style() {
        return join(this.color, this.decorations, this.shadow);
    }

    /**
     * Joins the parts of a look.
     *
     * @param color       the color, or {@code null}
     * @param decorations the decorations, or {@code null}
     * @param shadow      the shadow, or {@code null}
     * @return the non-null parts joined by spaces
     */
    static @NotNull String join(@Nullable String color, @Nullable String decorations, @Nullable String shadow) {
        final StringBuilder style = new StringBuilder();
        for (final String part : new String[]{color, decorations, shadow}) {
            if (part == null) continue;
            if (!style.isEmpty()) style.append(' ');
            style.append(part);
        }
        return style.toString();
    }
}
