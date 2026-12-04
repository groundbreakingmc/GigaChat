package com.github.groundbreakingmc.gigachat.common.placeholder;

import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.utils.time.TimeFormatter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The placeholders of the PlaceholderAPI expansion {@code gigachat}, such as
 * {@code %gigachat_format%}. Each module adds its own when it is created, so a placeholder of a
 * module switched off in {@code config.yml} still answers, with a message that says so.
 *
 * <p>Values are written for menus and scoreboards: {@code true} or {@code false}, numbers, text,
 * and components with § codes. A {@link Duration} is written as whole seconds, rounded up; with
 * {@value #FORMATTED} after the name, such as {@code %gigachat_cooldown_pm_formatted%}, it is
 * written with the units of {@code placeholders.yml}, such as {@code 1m 30s}. Without an online
 * player every placeholder is empty.
 *
 * <p>Placeholders are added while the plugin starts, before the expansion registers, and only
 * read afterwards, from any thread.
 */
public final class PlaceholderRegistry {

    /** Written after a placeholder whose value is a time, to get it with units. */
    public static final String FORMATTED = "_formatted";
    private static final LegacyComponentSerializer SECTION_COLORS = LegacyComponentSerializer.builder()
            .character('§').hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private final Predicate<GigaModule> running;
    private final Map<String, Placeholder> byName = new HashMap<>();
    /** Longest prefix first, so {@code channel_name_} is tried before a shorter prefix it starts with. */
    private final List<Placeholder> withArgument = new ArrayList<>();
    private volatile @Nullable Text<String> moduleDisabled;
    private volatile @Nullable TimeFormatter time;

    /**
     * Creates an empty registry.
     *
     * @param running tells whether a module runs, read on every request
     */
    public PlaceholderRegistry(@NotNull Predicate<GigaModule> running) {
        this.running = running;
    }

    /**
     * Adds a placeholder of a player, such as {@code chat_hidden}.
     *
     * @param owner the module whose data it shows
     * @param name  the name after {@code gigachat_}
     * @param value reads the value of an online player: a boolean, a number, text, a component,
     *              a {@link Duration}, or {@code null} for empty
     * @throws IllegalArgumentException if the name is taken
     */
    public void add(@NotNull GigaModule owner, @NotNull String name, @NotNull Function<Player, ?> value) {
        if (this.byName.putIfAbsent(name, new Placeholder(owner, name, (player, argument) -> value.apply(player))) != null) {
            throw new IllegalArgumentException("The placeholder " + name + " is taken");
        }
    }

    /**
     * Adds a placeholder that ends with an argument, such as {@code channel_name_<channel>}.
     *
     * @param owner  the module whose data it shows
     * @param prefix the name after {@code gigachat_} up to the argument, ending with {@code _}
     * @param value  reads the value of an online player for the argument, written as for
     *               {@link #add}; {@code null} if the argument names nothing, which leaves the
     *               placeholder as written so the mistake shows
     * @throws IllegalArgumentException if the prefix does not end with {@code _} or is taken
     */
    public void addWithArgument(@NotNull GigaModule owner, @NotNull String prefix,
                                @NotNull BiFunction<Player, String, ?> value) {
        if (!prefix.endsWith("_")) throw new IllegalArgumentException("The prefix " + prefix + " must end with _");
        for (final Placeholder placeholder : this.withArgument) {
            if (placeholder.name().equals(prefix)) throw new IllegalArgumentException("The placeholder " + prefix + " is taken");
        }
        this.withArgument.add(new Placeholder(owner, prefix, value));
        this.withArgument.sort(Comparator.comparingInt((Placeholder placeholder) -> placeholder.name().length()).reversed());
    }

    /**
     * Adds a list of a player, such as their ignored players: {@code <name>} is the whole list,
     * joined with commas, {@code <name>_count} its size, and {@code <name>_<n>} its element at
     * {@code n}, counted from 1, empty past the end. Menus without lists of their own show a list
     * with one slot per {@code n}; for pages, {@code n} may be counted with {@code +}, {@code -}
     * and {@code *}, such as {@code 2*9-6} for the third slot of the second page of nine.
     *
     * @param owner the module whose data it shows
     * @param name  the name after {@code gigachat_}
     * @param list  reads the list of an online player, in the order menus show it
     * @throws IllegalArgumentException if a name is taken
     */
    public void addList(@NotNull GigaModule owner, @NotNull String name, @NotNull Function<Player, List<String>> list) {
        this.add(owner, name, player -> String.join(", ", list.apply(player)));
        this.add(owner, name + "_count", player -> list.apply(player).size());
        this.addWithArgument(owner, name + "_", (player, argument) -> {
            final int index = index(argument);
            if (index < 1) return null;
            final List<String> elements = list.apply(player);
            return index <= elements.size() ? elements.get(index - 1) : "";
        });
    }

    /**
     * Counts a number written in digits joined by {@code +}, {@code -} and {@code *}, such as
     * {@code 3} or {@code 2*9-6}; {@code *} goes first.
     *
     * @return the number, or -1 for anything else and for numbers past {@link Integer#MAX_VALUE}
     */
    private static int index(String argument) {
        long total = 0;
        long product = 1;
        int sign = 1;
        int i = 0;
        while (true) {
            final int start = i;
            while (i < argument.length() && argument.charAt(i) >= '0' && argument.charAt(i) <= '9') i++;
            if (i == start || i - start > 9) return -1;
            product *= Long.parseLong(argument, start, i, 10);
            if (product > Integer.MAX_VALUE) return -1;
            if (i == argument.length()) break;

            final char operator = argument.charAt(i++);
            if (operator == '*') continue;
            total += sign * product;
            product = 1;
            if (operator == '+') sign = 1;
            else if (operator == '-') sign = -1;
            else return -1;
        }
        total += sign * product;
        return total > Integer.MAX_VALUE ? -1 : (int) Math.max(total, -1);
    }

    /**
     * Sets the texts the values are written with, from {@code placeholders.yml}.
     *
     * @param moduleDisabled the value of a placeholder whose module is switched off; its context is the module id
     * @param time           writes the times asked for with {@value #FORMATTED}
     */
    public void texts(@NotNull Text<String> moduleDisabled, @NotNull TimeFormatter time) {
        this.moduleDisabled = moduleDisabled;
        this.time = time;
    }

    /**
     * Returns the value of a placeholder.
     *
     * @param offline the player the value is for, or {@code null}
     * @param params  what follows {@code gigachat_}, such as {@code channel_name_global}
     * @return the value; empty without an online player; {@code null} if there is no such
     * placeholder, which leaves it as written
     */
    public @Nullable String value(@Nullable OfflinePlayer offline, @NotNull String params) {
        boolean formatted = false;
        Request request = this.find(params);
        if (request == null && params.endsWith(FORMATTED)) {
            request = this.find(params.substring(0, params.length() - FORMATTED.length()));
            formatted = true;
        }
        if (request == null) return null;

        final Placeholder placeholder = request.placeholder();
        if (!this.running.test(placeholder.owner())) {
            final Text<String> disabled = this.moduleDisabled;
            return disabled == null ? "" : SECTION_COLORS.serialize(disabled.render(placeholder.owner().id()));
        }
        final Player player = offline == null ? null : offline.getPlayer();
        if (player == null) return "";

        final Object value = placeholder.value().apply(player, request.argument());
        if (value == null) return request.argument() == null ? "" : null;
        if (formatted) {
            final TimeFormatter time = this.time;
            if (!(value instanceof Duration duration) || time == null) return null;
            return time.format(duration, 2);
        }
        return switch (value) {
            case Component component -> SECTION_COLORS.serialize(component);
            case Duration duration -> String.valueOf((duration.toMillis() + 999) / 1000);
            default -> value.toString();
        };
    }

    /** The placeholder of a name with its argument, or {@code null} if there is none. */
    private @Nullable Request find(String params) {
        final Placeholder exact = this.byName.get(params);
        if (exact != null) return new Request(exact, null);
        for (final Placeholder placeholder : this.withArgument) {
            if (params.length() > placeholder.name().length() && params.startsWith(placeholder.name())) {
                return new Request(placeholder, params.substring(placeholder.name().length()));
            }
        }
        return null;
    }

    /**
     * One placeholder.
     *
     * @param owner the module whose data it shows
     * @param name  the name, or the prefix before the argument
     * @param value reads the value; the argument is {@code null} for a placeholder without one
     */
    private record Placeholder(GigaModule owner, String name, BiFunction<Player, String, ?> value) {
    }

    /**
     * A placeholder found for a request.
     *
     * @param placeholder the placeholder
     * @param argument    what follows its prefix, or {@code null} for a placeholder without one
     */
    private record Request(Placeholder placeholder, @Nullable String argument) {
    }
}
