package com.github.groundbreakingmc.gigachat.common.text;

import com.github.groundbreakingmc.gikymessage.ResolverFactory;
import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the text a player wrote into the component shown as {@code {message}}: the color codes
 * the player may use, clickable links, and pieces such as mentions that the caller found.
 *
 * <p>Color codes are written {@code &c} and {@code &#ff8800}. A code needs the permission
 * {@code gigachat.color.<code>}, such as {@code gigachat.color.c} or {@code gigachat.color.l};
 * hex colors need {@code gigachat.color.hex}. Text shadows are written {@code $#000000},
 * {@code $#000000:80} with alpha, or {@code $000000}, and need {@code gigachat.color.shadow}; a
 * color code ends the shadow before it. Servers before 1.21.4 have no shadows: there an allowed
 * shadow code is removed from the message and changes nothing. A code the player may not use
 * stays as written. Links need {@code gigachat.chat.links}.
 */
public final class MessageBody {

    /** The permission prefix of color codes. */
    public static final String COLOR_PERMISSION = "gigachat.color.";
    /** The code that stands for hex colors in {@link ColorAccess}. */
    public static final char HEX = '#';
    /** The code that stands for text shadows in {@link ColorAccess}. */
    public static final char SHADOW = '$';
    private static final String CODES = "0123456789abcdefklmnor";
    private static final String LINK_PERMISSION = "gigachat.chat.links";
    /** A link starts after a character that is no letter or digit, or right after a color code. */
    private static final Pattern URL = Pattern.compile("(?i)(?:^|(?<=[^\\p{L}\\p{N}])|(?<=[&§][0-9a-fk-or])"
            + "|(?<=&#\\p{XDigit}{6}))(?:https?://|www\\.)[^\\s\"<>\\\\^`{|}]+");
    private static final NamedTextColor[] COLORS = {
            NamedTextColor.BLACK, NamedTextColor.DARK_BLUE, NamedTextColor.DARK_GREEN, NamedTextColor.DARK_AQUA,
            NamedTextColor.DARK_RED, NamedTextColor.DARK_PURPLE, NamedTextColor.GOLD, NamedTextColor.GRAY,
            NamedTextColor.DARK_GRAY, NamedTextColor.BLUE, NamedTextColor.GREEN, NamedTextColor.AQUA,
            NamedTextColor.RED, NamedTextColor.LIGHT_PURPLE, NamedTextColor.YELLOW, NamedTextColor.WHITE
    };

    private final @Nullable Text<Link> link;

    /**
     * Creates the renderer.
     *
     * @param link how a link looks; {@code null} leaves links as text
     */
    public MessageBody(@Nullable Text<Link> link) {
        this.link = link;
    }

    /**
     * Returns which codes a player on this server may use.
     *
     * @param player the player
     * @return the player's color access
     */
    public static @NotNull ColorAccess colorsOf(@NotNull Player player) {
        return code -> player.hasPermission(COLOR_PERMISSION
                + (code == HEX ? "hex" : code == SHADOW ? "shadow" : String.valueOf(code)));
    }

    /**
     * Lists the codes a player may use, for a message that another server renders.
     *
     * @param player the player
     * @return the codes, {@link #HEX} included for hex colors and {@link #SHADOW} for shadows
     */
    public static @NotNull String allowedCodes(@NotNull Player player) {
        final ColorAccess access = colorsOf(player);
        final StringBuilder codes = new StringBuilder();
        for (int i = 0; i < CODES.length(); i++) {
            if (access.allows(CODES.charAt(i))) codes.append(CODES.charAt(i));
        }
        if (access.allows(HEX)) codes.append(HEX);
        if (access.allows(SHADOW)) codes.append(SHADOW);
        return codes.toString();
    }

    /**
     * Renders a message.
     *
     * @param text   the message after the checks
     * @param colors the codes the sender may use
     * @param links  {@code true} if the sender may post clickable links
     * @param spans  pieces to put in place of parts of the text, such as mentions; may not overlap
     * @return the component, or {@code null} when there is nothing to format, so the text can be
     * inserted as plain text
     */
    public @Nullable Component render(@NotNull String text, @NotNull ColorAccess colors, boolean links,
                                      @NotNull List<Span> spans) {
        final List<Span> pieces = new ArrayList<>(spans);
        if (links && this.link != null) this.addLinks(text, pieces);
        if (pieces.isEmpty() && text.indexOf('&') < 0 && text.indexOf(SHADOW) < 0) return null;
        pieces.sort(Comparator.comparingInt(Span::start));

        final TextComponent.Builder body = Component.text();
        final StringBuilder run = new StringBuilder();
        Style style = Style.empty();
        boolean formatted = !pieces.isEmpty();
        int next = 0;
        for (int i = 0; i < text.length(); ) {
            if (next < pieces.size() && pieces.get(next).start() == i) {
                flush(body, run, style);
                body.append(pieces.get(next).component());
                i = pieces.get(next++).end();
                continue;
            }
            final char c = text.charAt(i);
            final int shadow = c == SHADOW && colors.allows(SHADOW) ? shadowLength(text, i) : 0;
            if (shadow > 0) {
                flush(body, run, style);
                if (TextShadows.SUPPORTED) style = TextShadows.with(style, shadowColor(text, i, shadow));
                formatted = true;
                i += shadow;
                continue;
            }
            if (c == '&' && i + 1 < text.length()) {
                final char code = Character.toLowerCase(text.charAt(i + 1));
                final TextColor hex = code == HEX ? hex(text, i + 2) : null;
                if (hex != null && colors.allows(HEX)) {
                    flush(body, run, style);
                    style = Style.style(hex);
                    formatted = true;
                    i += 8;
                    continue;
                }
                if (CODES.indexOf(code) >= 0 && colors.allows(code)) {
                    flush(body, run, style);
                    style = apply(style, code);
                    formatted = true;
                    i += 2;
                    continue;
                }
            }
            run.append(c);
            i++;
        }
        if (!formatted) return null;
        flush(body, run, style);
        return body.build();
    }

    /**
     * Tells whether a message shows nothing once the codes its sender may use are taken out, such
     * as {@code &c} alone.
     *
     * @param text   the message after the checks
     * @param colors the codes the sender may use
     * @return {@code true} if only spaces and usable codes are left
     */
    public static boolean isEmpty(@NotNull String text, @NotNull ColorAccess colors) {
        for (int i = 0; i < text.length(); ) {
            final char c = text.charAt(i);
            final int shadow = c == SHADOW && colors.allows(SHADOW) ? shadowLength(text, i) : 0;
            if (shadow > 0) {
                i += shadow;
                continue;
            }
            if (c == '&' && i + 1 < text.length()) {
                final char code = Character.toLowerCase(text.charAt(i + 1));
                if (code == HEX && hex(text, i + 2) != null && colors.allows(HEX)) {
                    i += 8;
                    continue;
                }
                if (CODES.indexOf(code) >= 0 && colors.allows(code)) {
                    i += 2;
                    continue;
                }
            }
            if (!Character.isWhitespace(c)) return false;
            i++;
        }
        return true;
    }

    private void addLinks(String text, List<Span> pieces) {
        final Matcher matcher = URL.matcher(text);
        while (matcher.find()) {
            final int start = matcher.start();
            final int end = matcher.end();
            final boolean overlaps = pieces.stream().anyMatch(piece -> start < piece.end() && piece.start() < end);
            if (overlaps) continue;
            final String address = matcher.group();
            final String url = address.regionMatches(true, 0, "http", 0, 4) ? address : "https://" + address;
            if (!isValid(url)) continue;
            pieces.add(new Span(start, end, this.link.render(new Link(address, url))));
        }
    }

    /** Clients from 1.21.5 on disconnect when a message they get links to a malformed address. */
    private static boolean isValid(String url) {
        try {
            new URI(url);
            return true;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    /**
     * Tells whether a player may post clickable links.
     *
     * @param player the player
     * @return {@code true} with the permission
     */
    public static boolean mayLink(@NotNull Player player) {
        return player.hasPermission(LINK_PERMISSION);
    }

    private static void flush(TextComponent.Builder body, StringBuilder run, Style style) {
        if (run.isEmpty()) return;
        body.append(Component.text(run.toString(), style));
        run.setLength(0);
    }

    private static Style apply(Style style, char code) {
        return switch (code) {
            case 'k' -> style.decoration(TextDecoration.OBFUSCATED, true);
            case 'l' -> style.decoration(TextDecoration.BOLD, true);
            case 'm' -> style.decoration(TextDecoration.STRIKETHROUGH, true);
            case 'n' -> style.decoration(TextDecoration.UNDERLINED, true);
            case 'o' -> style.decoration(TextDecoration.ITALIC, true);
            case 'r' -> Style.empty();
            // A color ends the decorations before it, as in vanilla codes.
            default -> Style.style(COLORS[Character.digit(code, 16)]);
        };
    }

    /**
     * The length of a shadow code at a position: {@code $}, an optional {@code #}, six hex digits
     * and an optional {@code :} with two hex digits of alpha; 0 if there is none.
     */
    private static int shadowLength(String text, int at) {
        final int digits = at + 1 < text.length() && text.charAt(at + 1) == '#' ? at + 2 : at + 1;
        if (!hexDigits(text, digits, 6)) return 0;
        final int end = digits + 6;
        return (end + 3 <= text.length() && text.charAt(end) == ':' && hexDigits(text, end + 1, 2) ? end + 3 : end) - at;
    }

    /** The alpha and color of a shadow code that {@link #shadowLength} measured; opaque without alpha. */
    private static int shadowColor(String text, int at, int length) {
        final int digits = text.charAt(at + 1) == '#' ? at + 2 : at + 1;
        final int rgb = Integer.parseInt(text, digits, digits + 6, 16);
        final int alpha = at + length > digits + 6 ? Integer.parseInt(text, digits + 7, digits + 9, 16) : 0xFF;
        return alpha << 24 | rgb;
    }

    private static boolean hexDigits(String text, int from, int count) {
        if (from + count > text.length()) return false;
        for (int i = from; i < from + count; i++) {
            if (Character.digit(text.charAt(i), 16) < 0) return false;
        }
        return true;
    }

    private static @Nullable TextColor hex(String text, int from) {
        return hexDigits(text, from, 6) ? TextColor.color(Integer.parseInt(text, from, from + 6, 16)) : null;
    }

    /**
     * Which color codes a sender may use.
     */
    @FunctionalInterface
    public interface ColorAccess {

        /** Allows no codes, for senders without color permissions. */
        ColorAccess NONE = code -> false;

        /**
         * Tells whether a code may be used.
         *
         * @param code a small letter or digit of {@code &}-codes, {@link #HEX} or {@link #SHADOW}
         * @return {@code true} if it may
         */
        boolean allows(char code);

        /**
         * Returns the access of a sender on another server.
         *
         * @param codes the codes its server listed with {@link #allowedCodes}
         * @return the access
         */
        static @NotNull ColorAccess of(@NotNull String codes) {
            return code -> codes.indexOf(code) >= 0;
        }
    }

    /**
     * A link in a message: the render context of the link template.
     *
     * @param text the link as the player wrote it, shown as {@code {link}}
     * @param url  the address a click opens, with {@code https://} added if the player left it out, as {@code {url}}
     */
    public record Link(@NotNull String text, @NotNull String url) {

        /** The placeholders of the link template. */
        public static final ResolverFactory<Link> PLACEHOLDERS = key -> switch (key) {
            case "link" -> (link, value) -> value.text(link.text());
            case "url" -> (link, value) -> value.text(link.url());
            default -> null;
        };
    }

    /**
     * A piece put in place of part of the text.
     *
     * @param start     where it starts in the text
     * @param end       where it ends, exclusive
     * @param component what is shown instead
     */
    public record Span(int start, int end, @NotNull Component component) {
    }
}
