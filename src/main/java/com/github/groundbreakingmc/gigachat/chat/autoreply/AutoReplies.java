package com.github.groundbreakingmc.gigachat.chat.autoreply;

import com.github.groundbreakingmc.gigachat.common.config.Durations;
import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import com.github.groundbreakingmc.mylib.config.Config;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.logging.Logger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Answers chat messages that match a pattern from {@code autoreplies.yml}, such as a question
 * about the server address. Replies are checked in file order; the first one that matches and is
 * not cooling down answers. Immutable apart from the cooldowns: a reload builds new replies.
 */
public final class AutoReplies {

    /** No replies, while {@code autoreplies.yml} has none. */
    public static final AutoReplies NONE = new AutoReplies(List.of());

    private static final String FILE = "autoreplies.yml";
    private static final double VERSION = 1.0;

    private final List<Entry> entries;

    private AutoReplies(List<Entry> entries) {
        this.entries = List.copyOf(entries);
    }

    /**
     * Called when a player leaves: drops the per-player cooldowns that are over, of every player.
     * Cooldowns still running stay, so leaving does not reset them.
     */
    public void forgetExpired() {
        final long now = System.currentTimeMillis();
        for (final Entry entry : this.entries) {
            entry.lastByPlayer().values().removeIf(last -> now - last >= entry.cooldownMillis());
        }
    }

    /**
     * Loads {@code autoreplies.yml}, creating it from the jar when missing.
     *
     * @param files               the files of this reload
     * @param logger              receives warnings about unknown placeholders
     * @param integrations        where reply placeholders read prefixes and PlaceholderAPI values
     * @param miniMessagePrefixes {@code true} if prefixes are written in MiniMessage
     * @return the replies
     * @throws ConfigException if a pattern, a target or a reply cannot be used
     */
    public static @NotNull AutoReplies load(@NotNull YamlFiles files, @NotNull Logger logger,
                                            @NotNull Integrations integrations, boolean miniMessagePrefixes) {
        final Config config = files.get(FILE, VERSION);
        if (!config.boolOr("enable", true)) return NONE;
        final Placeholders<Player> placeholders = Placeholders.<Player>builder(integrations, miniMessagePrefixes)
                .sender(player -> player)
                .build();

        final List<Entry> entries = new ArrayList<>();
        final List<Config> raw = config.sectionListOr("replies", List.of());
        for (int i = 0; i < raw.size(); i++) {
            final Config entry = raw.get(i);
            final String path = "replies[" + i + "]";
            final Pattern pattern;
            try {
                // UNICODE_CHARACTER_CLASS: without it \\b and \\w treat only Latin letters as letters,
                // so a Cyrillic word between \\b would never match.
                pattern = Pattern.compile(entry.strOr("match", ""),
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS);
            } catch (PatternSyntaxException e) {
                throw new ConfigException(FILE, path + ".match", "is not a valid pattern: " + e.getDescription());
            }
            final String to = entry.strOr("to", "sender").toLowerCase(Locale.ROOT);
            if (!to.equals("sender") && !to.equals("everyone")) {
                throw new ConfigException(FILE, path + ".to", "must be sender or everyone, got '" + to + "'");
            }
            entries.add(new Entry(
                    pattern,
                    to.equals("everyone"),
                    entry.boolOr("hide-message", false),
                    Durations.millis(entry, FILE + ", " + path, "cooldown", "0"),
                    new Texts(FILE + ", " + path, entry).template("reply", placeholders, logger).text()
            ));
        }
        return new AutoReplies(entries);
    }

    /**
     * Finds the reply to a message and starts its cooldown.
     *
     * @param sender the player who wrote it
     * @param text   the message after the checks
     * @return the reply, or {@code null} if none matches or all matching ones cool down
     */
    public @Nullable Reply match(@NotNull Player sender, @NotNull String text) {
        for (final Entry entry : this.entries) {
            if (entry.pattern().matcher(text).find() && entry.tryUse(sender.getUniqueId())) {
                return new Reply(entry.reply().render(sender), entry.toEveryone(), entry.hideMessage());
            }
        }
        return null;
    }

    /**
     * An answer to a message.
     *
     * @param message     what is said
     * @param toEveryone  {@code true} to say it to everyone who received the message, otherwise only to its author
     * @param hideMessage {@code true} if the message itself is not sent
     */
    public record Reply(@NotNull Component message, boolean toEveryone, boolean hideMessage) {
    }

    private record Entry(Pattern pattern, boolean toEveryone, boolean hideMessage, long cooldownMillis,
                         Text<Player> reply, Map<UUID, Long> lastByPlayer, AtomicLong lastForEveryone) {

        Entry(Pattern pattern, boolean toEveryone, boolean hideMessage, long cooldownMillis, Text<Player> reply) {
            this(pattern, toEveryone, hideMessage, cooldownMillis, reply, new ConcurrentHashMap<>(), new AtomicLong());
        }

        /** A reply to everyone cools down for everyone; a reply to the author, for that author. */
        boolean tryUse(UUID playerId) {
            if (this.cooldownMillis <= 0) return true;
            final long now = System.currentTimeMillis();
            if (this.toEveryone) {
                final long last = this.lastForEveryone.get();
                return now - last >= this.cooldownMillis && this.lastForEveryone.compareAndSet(last, now);
            }
            final Long last = this.lastByPlayer.get(playerId);
            if (last != null && now - last < this.cooldownMillis) return false;
            this.lastByPlayer.put(playerId, now);
            return true;
        }
    }
}
