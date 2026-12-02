package com.github.groundbreakingmc.gigachat.common.player;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Reads the typed tokens of a message look and tells which part each one sets.
 *
 * <ul>
 *     <li>A color: one of the 16 names, {@code &0}–{@code &f}, {@code #rrggbb} or {@code &#rrggbb};
 *     a gradient is such colors joined by {@code -}, such as {@code #ff5555-#5555ff}.</li>
 *     <li>A decoration: {@code bold}, {@code italic}, {@code underlined} (or {@code underline}),
 *     {@code strikethrough}, {@code obfuscated}, or {@code &l}, {@code &o}, {@code &n},
 *     {@code &m}, {@code &k}.</li>
 *     <li>A shadow: {@code $#rrggbb} or {@code $rrggbb}, optionally with alpha as {@code :aa};
 *     a gradient is such stops joined by {@code -}, the first one starting with {@code $}, such
 *     as {@code $#000000-#333333:80}.</li>
 * </ul>
 *
 * <p>Codes written together, such as {@code &6&l}, are read one by one. Values are normalized:
 * lowercase, named and {@code &} colors as names, gradient stops as {@code #rrggbb}, decorations
 * as words in a fixed order, shadows as {@code $#rrggbb[:aa]} with the next stops as
 * {@code #rrggbb[:aa]}.
 *
 * <p>Each value needs a permission under {@value #PERMISSION}: {@code color.<name>} for a named
 * color, {@code hex} for a hex color, {@code gradient} for a color gradient of any colors,
 * {@code style.<decoration>}, {@code shadow}, and {@code shadow-gradient} for a shadow gradient.
 */
public final class StyleTokens {

    /** The prefix of the permissions of look values. */
    public static final String PERMISSION = "gigachat.chatcolor.";
    /** The color names in the order of their {@code &} codes. */
    public static final List<String> COLORS = List.of(
            "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple", "gold", "gray",
            "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white");
    /** The decoration words in the order they are stored. */
    public static final List<String> DECORATIONS = List.of("bold", "italic", "underlined", "strikethrough", "obfuscated");
    /** The decoration codes in the order of {@link #DECORATIONS}. */
    private static final String DECORATION_CODES = "lonmk";
    /** Several {@code &} codes written together. */
    private static final Pattern CODE_RUN = Pattern.compile("(?:&[0-9a-fk-o]|&#[0-9a-f]{6}){2,}");

    private StyleTokens() {
    }

    /**
     * Splits typed text into tokens at spaces.
     *
     * @param typed such as {@code gold bold}
     * @return the tokens; empty for blank text
     */
    public static @NotNull List<String> split(@NotNull String typed) {
        final String trimmed = typed.trim();
        return trimmed.isEmpty() ? List.of() : List.of(trimmed.split("\\s+"));
    }

    /**
     * Tells whether a typed token sets any part of a look.
     *
     * @param typed one token
     * @return {@code true} for a color, decoration or shadow
     */
    public static boolean isToken(@NotNull String typed) {
        return read(List.of(typed), null) instanceof Reading.Valid;
    }

    /**
     * Reads typed tokens into a look.
     *
     * @param typed the tokens, in any case
     * @param only  the part every token must set, or {@code null} for any part
     * @return the look with the permissions its values need, or the first token that cannot be used
     */
    public static @NotNull Reading read(@NotNull List<String> typed, @Nullable StylePart only) {
        String color = null;
        String shadow = null;
        final boolean[] decorations = new boolean[DECORATIONS.size()];
        final Set<String> permissions = new LinkedHashSet<>();
        for (final String raw : typed) {
            for (final String token : expand(raw.toLowerCase(Locale.ROOT))) {
                final Piece piece = classify(token);
                if (piece == null) return new Reading.Invalid(raw, Problem.UNKNOWN);
                if (only != null && piece.part() != only) return new Reading.Invalid(raw, Problem.WRONG_PART);
                switch (piece.part()) {
                    case COLOR -> {
                        if (color != null) return new Reading.Invalid(raw, Problem.REPEATED);
                        color = piece.value();
                    }
                    case DECORATIONS -> decorations[DECORATIONS.indexOf(piece.value())] = true;
                    case SHADOW -> {
                        if (shadow != null) return new Reading.Invalid(raw, Problem.REPEATED);
                        shadow = piece.value();
                    }
                }
                permissions.addAll(piece.permissions());
            }
        }
        final Look look = new Look(color, decorations(decorations), shadow);
        for (final StylePart part : StylePart.values()) {
            final String value = look.get(part);
            if (value != null && value.length() > PlayerSetting.MAX_LENGTH) return new Reading.Invalid(value, Problem.TOO_LONG);
        }
        return new Reading.Valid(look, List.copyOf(permissions));
    }

    /**
     * Writes a look with {@code &} codes, for plugins that read legacy text. A gradient keeps only
     * its first color, and a shadow is left out: the codes have neither.
     *
     * @param look the look
     * @return such as {@code &6&l} or {@code &#ff5555&o}; empty for an empty look
     */
    public static @NotNull String legacy(@NotNull Look look) {
        final StringBuilder codes = new StringBuilder();
        if (look.color() != null) {
            final String color = firstStop(look.color());
            final int named = COLORS.indexOf(color);
            codes.append(named >= 0 ? "&" + Character.forDigit(named, 16) : "&" + color);
        }
        for (final String decoration : decorationsOf(look)) {
            codes.append('&').append(DECORATION_CODES.charAt(DECORATIONS.indexOf(decoration)));
        }
        return codes.toString();
    }

    /**
     * Writes a look as MiniMessage opening tags, for plugins that read MiniMessage. A shadow
     * gradient keeps only its first stop: MiniMessage has no shadow gradient.
     *
     * @param look the look
     * @return such as {@code <gold><bold>} or {@code <gradient:#ff5555:#5555ff><shadow:#000000:0.5>};
     * empty for an empty look
     */
    public static @NotNull String miniMessage(@NotNull Look look) {
        final StringBuilder tags = new StringBuilder();
        if (look.color() != null) {
            tags.append(look.color().indexOf('-') >= 0
                    ? "<gradient:" + look.color().replace('-', ':') + '>'
                    : '<' + look.color() + '>');
        }
        for (final String decoration : decorationsOf(look)) {
            tags.append('<').append(decoration).append('>');
        }
        if (look.shadow() != null) {
            // Stored as $#rrggbb[:aa]; MiniMessage takes the alpha as a fraction.
            final String stop = firstStop(look.shadow().substring(1));
            final int colon = stop.indexOf(':');
            tags.append("<shadow:").append(colon < 0 ? stop : stop.substring(0, colon));
            if (colon >= 0) {
                final double alpha = Integer.parseInt(stop.substring(colon + 1), 16) / 255.0;
                tags.append(':').append(String.format(Locale.ROOT, "%.2f", alpha));
            }
            tags.append('>');
        }
        return tags.toString();
    }

    private static String firstStop(String value) {
        final int dash = value.indexOf('-');
        return dash < 0 ? value : value.substring(0, dash);
    }

    private static List<String> decorationsOf(Look look) {
        return look.decorations() == null ? List.of() : split(look.decorations());
    }

    private static List<String> expand(String token) {
        if (!CODE_RUN.matcher(token).matches()) return List.of(token);
        final List<String> codes = new ArrayList<>();
        for (int i = 0; i < token.length(); ) {
            final int length = token.charAt(i + 1) == '#' ? 8 : 2;
            codes.add(token.substring(i, i + length));
            i += length;
        }
        return codes;
    }

    private static @Nullable Piece classify(String token) {
        if (token.startsWith("$")) return shadow(token);
        if (token.indexOf('-') >= 0) return gradient(token);
        final Piece color = color(token);
        if (color != null) return color;
        final String decoration = decoration(token);
        return decoration == null ? null
                : new Piece(StylePart.DECORATIONS, decoration, List.of(PERMISSION + "style." + decoration));
    }

    private static @Nullable Piece color(String token) {
        final String name = colorName(token);
        if (name != null) return new Piece(StylePart.COLOR, name, List.of(PERMISSION + "color." + name));
        final int at = token.startsWith("&#") ? 2 : token.startsWith("#") ? 1 : -1;
        final String hex = at > 0 && token.length() == at + 6 ? hex(token, at) : null;
        return hex == null ? null : new Piece(StylePart.COLOR, '#' + hex, List.of(PERMISSION + "hex"));
    }

    private static @Nullable String colorName(String token) {
        if (COLORS.contains(token)) return token;
        if (token.length() == 2 && token.charAt(0) == '&') {
            final int code = Character.digit(token.charAt(1), 16);
            if (code >= 0) return COLORS.get(code);
        }
        return null;
    }

    private static @Nullable Piece gradient(String token) {
        final String[] stops = token.split("-", -1);
        final StringBuilder value = new StringBuilder();
        for (final String stop : stops) {
            final Piece color = color(stop);
            if (color == null) return null;
            if (!value.isEmpty()) value.append('-');
            final NamedTextColor named = NamedTextColor.NAMES.value(color.value());
            value.append(named != null ? String.format("#%06x", named.value()) : color.value());
        }
        return new Piece(StylePart.COLOR, value.toString(), List.of(PERMISSION + "gradient"));
    }

    private static @Nullable String decoration(String token) {
        if (token.equals("underline")) return "underlined";
        if (DECORATIONS.contains(token)) return token;
        if (token.length() == 2 && token.charAt(0) == '&') {
            final int index = DECORATION_CODES.indexOf(token.charAt(1));
            if (index >= 0) return DECORATIONS.get(index);
        }
        return null;
    }

    private static @Nullable Piece shadow(String token) {
        final String[] stops = token.split("-", -1);
        final StringBuilder value = new StringBuilder();
        for (final String stop : stops) {
            int at = stop.startsWith("$") ? 1 : 0;
            if (at < stop.length() && stop.charAt(at) == '#') at++;
            final String rgb = hex(stop, at);
            if (rgb == null) return null;
            final int end = at + 6;
            final String alpha = end == stop.length() ? ""
                    : stop.length() == end + 3 && stop.charAt(end) == ':' ? hex(stop.substring(end + 1)) : null;
            if (alpha == null) return null;
            value.append(value.isEmpty() ? "$#" : "-#").append(rgb);
            if (!alpha.isEmpty()) value.append(':').append(alpha);
        }
        return new Piece(StylePart.SHADOW, value.toString(),
                List.of(PERMISSION + (stops.length == 1 ? "shadow" : "shadow-gradient")));
    }

    /** The six hex digits at a position, or {@code null} if there are not six. */
    private static @Nullable String hex(String text, int from) {
        if (from + 6 > text.length()) return null;
        final String digits = text.substring(from, from + 6);
        return hex(digits) == null ? null : digits;
    }

    /** The text if it is only hex digits, else {@code null}. */
    private static @Nullable String hex(String digits) {
        for (int i = 0; i < digits.length(); i++) {
            if (!HexFormat.isHexDigit(digits.charAt(i))) return null;
        }
        return digits;
    }

    private static @Nullable String decorations(boolean[] chosen) {
        final StringBuilder words = new StringBuilder();
        for (int i = 0; i < chosen.length; i++) {
            if (!chosen[i]) continue;
            if (!words.isEmpty()) words.append(' ');
            words.append(DECORATIONS.get(i));
        }
        return words.isEmpty() ? null : words.toString();
    }

    /** One value a token sets, with the permissions it needs. */
    private record Piece(StylePart part, String value, List<String> permissions) {
    }

    /**
     * Why a token cannot be used.
     */
    public enum Problem {
        /** It is not a color, decoration or shadow. */
        UNKNOWN,
        /** It sets another part than the one asked for. */
        WRONG_PART,
        /** It is a second color or a second shadow. */
        REPEATED,
        /** A part grew longer than {@link PlayerSetting#MAX_LENGTH}; the token is that part. */
        TOO_LONG
    }

    /**
     * What typed tokens make.
     */
    public sealed interface Reading {

        /**
         * Tokens that make a look.
         *
         * @param look        the parts the tokens set; the others are {@code null}
         * @param permissions the permissions the values need, each once
         */
        record Valid(@NotNull Look look, @NotNull List<String> permissions) implements Reading {

            /**
             * Lists the values someone may not use.
             *
             * @param who the player whose look it would be
             * @return the missing permissions without {@value StyleTokens#PERMISSION}, such as {@code gradient}
             * or {@code style.bold}; empty if every value is allowed
             */
            public @NotNull List<String> denied(@NotNull Permissible who) {
                final List<String> denied = new ArrayList<>();
                for (final String permission : this.permissions) {
                    if (!who.hasPermission(permission)) denied.add(permission.substring(PERMISSION.length()));
                }
                return denied;
            }
        }

        /**
         * A token that cannot be used.
         *
         * @param token   the token as typed
         * @param problem why
         */
        record Invalid(@NotNull String token, @NotNull Problem problem) implements Reading {
        }
    }
}
