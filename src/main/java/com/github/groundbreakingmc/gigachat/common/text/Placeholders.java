package com.github.groundbreakingmc.gigachat.common.text;

import com.github.groundbreakingmc.gikymessage.ResolverFactory;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.gikymessage.ValueResolver;
import com.github.groundbreakingmc.mylib.vault.utils.PlayerMeta;
import me.clip.placeholderapi.expansion.Relational;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The placeholders of one kind of message and the players they refer to.
 *
 * <p>Player keys always name the player: {@code {sender:name}} is who wrote the message,
 * {@code {viewer:name}} who sees it, {@code {target:name}} whom a private message is for. The
 * prefix tells a server owner that other players are there too. {@code {rel:identifier_params}}
 * is a relational PlaceholderAPI placeholder between the viewer and the sender. Keys without a
 * prefix belong to the message itself, such as {@code {message}}. Each kind of message lists
 * which players it has.
 *
 * <p>Every player offers the same keys: {@code name}, {@code display_name}, {@code prefix},
 * {@code suffix} and PlaceholderAPI placeholders written without percent signs, such as
 * {@code {sender:vault_group}}.
 *
 * @param <C> the render context
 */
public final class Placeholders<C> {

    /** The scope of the player who wrote the message. */
    public static final String SENDER = "sender";
    /** The scope of the player who sees the message. */
    public static final String VIEWER = "viewer";
    /** The scope of relational placeholders between the viewer and the sender. */
    private static final String RELATIONAL = "rel";

    // One instance per parser: a binding parses a raw value again only for a different string
    // or parser instance, so the same parser must be reported every time.
    private static final LegacyComponentSerializer SECTION_COLORS =
            LegacyComponentSerializer.builder().character('§').hexColors().build();
    /**
     * Prefixes and PlaceholderAPI values color text with {@code &} and {@code §}, even both in
     * one value such as {@code &r§4Admin &r}; {@code &#RRGGBB} and {@code &x&R&R&G&G&B&B} included.
     */
    private static final Function<String, Component> LEGACY_COLORS =
            raw -> SECTION_COLORS.deserialize(sectionCodes(raw));
    private static final Function<String, Component> MINI_MESSAGE =
            raw -> MiniMessage.miniMessage().deserialize(raw);

    private final Integrations integrations;
    private final boolean miniMessagePrefixes;
    private final Map<String, ValueResolver<C>> own;
    private final Map<String, Function<C, @Nullable Player>> players;
    private final boolean relational;
    private boolean prefixWarned;
    private final Map<String, Function<C, @Nullable Map<String, Component>>> remote;
    /** One-placeholder templates of {@link #snapshot}, compiled on first use. */
    private final Map<String, Text<C>> senderValues = new ConcurrentHashMap<>();

    private Placeholders(Builder<C> builder) {
        this.integrations = builder.integrations;
        this.miniMessagePrefixes = builder.miniMessagePrefixes;
        this.own = Map.copyOf(builder.own);
        this.players = Map.copyOf(builder.players);
        this.relational = this.players.containsKey(SENDER) && this.players.containsKey(VIEWER);
        this.remote = Map.copyOf(builder.remote);
    }

    /**
     * Starts describing a kind of message.
     *
     * @param integrations        where prefixes and PlaceholderAPI values come from
     * @param miniMessagePrefixes {@code true} if prefixes and suffixes are written in MiniMessage, otherwise with {@code &} codes
     * @param <C>                 the render context
     * @return a builder
     */
    public static <C> @NotNull Builder<C> builder(@NotNull Integrations integrations, boolean miniMessagePrefixes) {
        return new Builder<>(integrations, miniMessagePrefixes);
    }

    /**
     * Compiles a template.
     *
     * @param raw  the template
     * @param warn receives a warning for each placeholder that no source knows; it stays as {@code {key}}
     * @return the compiled template
     * @throws com.github.groundbreakingmc.gikymessage.TextFormatException if the template is broken
     */
    public @NotNull Template<C> compile(@NotNull String raw, @NotNull Consumer<String> warn) {
        final boolean[] viewerDependent = {false};
        final Set<String> senderKeys = new HashSet<>();
        final ResolverFactory<C> factory = key -> {
            final int colon = key.indexOf(':');
            final String scope = colon < 0 ? "" : key.substring(0, colon);
            if (scope.equals(VIEWER) || scope.equals(RELATIONAL)) viewerDependent[0] = true;

            final String name = colon < 0 ? key : key.substring(colon + 1);
            if (scope.equals(SENDER)) senderKeys.add(name);
            final ValueResolver<C> resolver = this.resolver(key, scope, name);
            if (resolver == null) {
                warn.accept("unknown placeholder {" + key + "}; write \\{ to show a brace as text");
            } else if ((name.equals("prefix") || name.equals("suffix")) && !this.integrations.meta().available()
                    && !this.prefixWarned) {
                // Once per kind of message: the same reason holds for every template.
                this.prefixWarned = true;
                warn.accept("{" + key + "} and other prefixes stay empty: install LuckPerms, or Vault with a permission plugin");
            }
            return resolver;
        };
        final Text<C> text = Text.of(raw, factory);
        return new Template<>(text, viewerDependent[0], Set.copyOf(senderKeys));
    }

    /**
     * Computes the sender's values of the given keys, for a message that another server renders.
     *
     * @param keys    the names under {@code sender:}, from {@link Template#senderKeys()}
     * @param context a context whose sender is an online player
     * @return each key's value as the sender looks now
     */
    public @NotNull Map<String, Component> snapshot(@NotNull Set<String> keys, @NotNull C context) {
        final Map<String, Component> values = new HashMap<>(keys.size());
        for (final String key : keys) {
            values.put(key, this.senderValues.computeIfAbsent(key,
                    name -> Text.of("{" + SENDER + ':' + name + '}', this::single)).render(context));
        }
        return values;
    }

    /** Resolves one sender key, for the one-placeholder templates of {@link #snapshot}. */
    private @Nullable ValueResolver<C> single(String key) {
        final int colon = key.indexOf(':');
        return colon < 0 ? null : this.resolver(key, key.substring(0, colon), key.substring(colon + 1));
    }

    private @Nullable ValueResolver<C> resolver(String key, String scope, String name) {
        if (scope.isEmpty()) return this.own.get(key);
        if (scope.equals(RELATIONAL)) return this.relational ? this.relational(name) : null;
        final Function<C, Player> player = this.players.get(scope);
        if (player == null) return null;
        final ValueResolver<C> live = this.playerValue(player, name);
        final Function<C, @Nullable Map<String, Component>> remote = this.remote.get(scope);
        if (remote == null || live == null) return live;
        // A player on another server: its values came with the message.
        return (context, value) -> {
            final Map<String, Component> values = remote.apply(context);
            if (values == null) live.resolve(context, value);
            else value.component(values.getOrDefault(name, Component.empty()));
        };
    }

    private @Nullable ValueResolver<C> playerValue(Function<C, Player> player, String name) {
        return switch (name) {
            case "name" -> (context, value) -> value.text(nameOf(player.apply(context)));
            case "display_name" -> (context, value) -> {
                final Player target = player.apply(context);
                value.component(target == null ? Component.empty() : target.displayName());
            };
            case "prefix", "suffix" -> {
                final boolean prefix = name.equals("prefix");
                final Function<String, Component> parser = this.miniMessagePrefixes ? MINI_MESSAGE : LEGACY_COLORS;
                yield (context, value) -> {
                    final Player target = player.apply(context);
                    final PlayerMeta meta = this.integrations.meta();
                    value.component(target == null ? "" : prefix ? meta.prefix(target) : meta.suffix(target), parser);
                };
            }
            default -> this.papi(player, name);
        };
    }

    /** A PlaceholderAPI placeholder: {@code identifier_params}, as in {@code %vault_group%}. */
    private @Nullable ValueResolver<C> papi(Function<C, Player> player, String name) {
        final int separator = name.indexOf('_');
        if (separator <= 0) return null;
        final String identifier = name.substring(0, separator);
        final String params = name.substring(separator + 1);
        return (context, value) -> {
            final Player target = player.apply(context);
            final var expansion = this.integrations.expansion(identifier);
            // No player, as for the console or another server's sender: the value is empty.
            if (target == null) {
                value.text("");
                return;
            }
            reportPapi(value, expansion == null ? null : expansion.onRequest(target, params));
        };
    }

    private @Nullable ValueResolver<C> relational(String name) {
        final int separator = name.indexOf('_');
        if (separator <= 0) return null;
        final String identifier = name.substring(0, separator);
        final String params = name.substring(separator + 1);
        final Function<C, Player> viewer = this.players.get(VIEWER);
        final Function<C, Player> author = this.players.get(SENDER);
        final BiFunction<Player, Player, String> request = (one, two) ->
                this.integrations.expansion(identifier) instanceof Relational relational
                        ? relational.onPlaceholderRequest(one, two, params)
                        : null;
        return (context, value) -> {
            final Player one = viewer.apply(context);
            final Player two = author.apply(context);
            // Without both players, as for the console or another server's sender, the value is empty.
            if (one == null || two == null) {
                value.text("");
                return;
            }
            reportPapi(value, request.apply(one, two));
        };
    }

    /**
     * Parses text colored the way prefixes are: {@code &} and {@code §} codes, hex colors included.
     *
     * @param raw the text
     * @return the text with its colors
     */
    public static @NotNull Component legacyColors(@NotNull String raw) {
        return LEGACY_COLORS.apply(raw);
    }

    /**
     * Returns the values of a sender that is not a player, such as the console: its name under
     * {@code name} and {@code display_name}. Its other keys are empty.
     *
     * @param name the sender's name, as {@link #legacyColors} parses it
     * @return the values
     */
    public static @NotNull Map<String, Component> nameValues(@NotNull Component name) {
        return Map.of("name", name, "display_name", name);
    }

    /** Writes every {@code &} code with {@code §}; an {@code &} before anything else stays. */
    static @NotNull String sectionCodes(@NotNull String raw) {
        if (raw.indexOf('&') < 0) return raw;
        final char[] chars = raw.toCharArray();
        for (int i = 0; i < chars.length - 1; i++) {
            if (chars[i] == '&' && "0123456789abcdefklmnorx#".indexOf(Character.toLowerCase(chars[i + 1])) >= 0) {
                chars[i] = '§';
            }
        }
        return new String(chars);
    }

    /** Plain text as it is; colored text is parsed. {@code null} keeps the placeholder literal. */
    private static void reportPapi(ValueResolver.Value value, @Nullable String raw) {
        if (raw == null || raw.indexOf('&') < 0 && raw.indexOf('§') < 0) value.text(raw);
        else value.component(raw, LEGACY_COLORS);
    }

    private static String nameOf(@Nullable Player player) {
        return player == null ? "" : player.getName();
    }

    /**
     * Describes a kind of message.
     *
     * @param <C> the render context
     */
    public static final class Builder<C> {

        private final Integrations integrations;
        private final boolean miniMessagePrefixes;
        private final Map<String, ValueResolver<C>> own = new HashMap<>();
        private final Map<String, Function<C, @Nullable Player>> players = new HashMap<>();
        private final Map<String, Function<C, @Nullable Map<String, Component>>> remote = new HashMap<>();

        private Builder(Integrations integrations, boolean miniMessagePrefixes) {
            this.integrations = integrations;
            this.miniMessagePrefixes = miniMessagePrefixes;
        }

        /**
         * Adds the player who wrote the message, under {@code sender:}.
         *
         * @param sender finds the sender in the context; {@code null} for the console
         * @return this builder
         */
        public @NotNull Builder<C> sender(@NotNull Function<C, @Nullable Player> sender) {
            return this.player(SENDER, sender);
        }

        /**
         * Adds a sender who may be on another server: when the context has no player, the values
         * that came with the message are used.
         *
         * @param sender finds the sender in the context; {@code null} when not on this server
         * @param remote finds the values that came with the message; {@code null} for a local sender
         * @return this builder
         */
        public @NotNull Builder<C> sender(@NotNull Function<C, @Nullable Player> sender,
                                          @NotNull Function<C, @Nullable Map<String, Component>> remote) {
            return this.player(SENDER, sender, remote);
        }

        /**
         * Adds a player under a prefix, such as {@code target}.
         *
         * @param scope  the prefix without the colon
         * @param player finds the player in the context; may return {@code null}, for example for
         *               the console, and the values are then empty
         * @return this builder
         */
        public @NotNull Builder<C> player(@NotNull String scope, @NotNull Function<C, @Nullable Player> player) {
            this.players.put(scope, player);
            return this;
        }

        /**
         * Adds a player under a prefix who may also be someone else: when the context has no
         * player, the given values are used, such as those of {@link #nameValues} for the console.
         *
         * @param scope  the prefix without the colon
         * @param player finds the player in the context; {@code null} when it is someone else
         * @param values finds the values of that someone else; {@code null} for a player
         * @return this builder
         */
        public @NotNull Builder<C> player(@NotNull String scope, @NotNull Function<C, @Nullable Player> player,
                                          @NotNull Function<C, @Nullable Map<String, Component>> values) {
            this.remote.put(scope, values);
            return this.player(scope, player);
        }

        /**
         * Adds the player who sees the message, under {@code viewer:}. With a sender as well, the
         * {@code rel:} placeholders between the two become available.
         *
         * @param viewer finds the viewer in the context; {@code null} for the console
         * @return this builder
         */
        public @NotNull Builder<C> viewer(@NotNull Function<C, @Nullable Player> viewer) {
            return this.player(VIEWER, viewer);
        }

        /**
         * Adds a key of the message itself, written without a prefix, such as {@code message}.
         *
         * @param key      the key without braces
         * @param resolver reports its value
         * @return this builder
         */
        public @NotNull Builder<C> own(@NotNull String key, @NotNull ValueResolver<C> resolver) {
            this.own.put(key, resolver);
            return this;
        }

        /**
         * Finishes the description.
         *
         * @return the placeholders
         */
        public @NotNull Placeholders<C> build() {
            return new Placeholders<>(this);
        }
    }
}
