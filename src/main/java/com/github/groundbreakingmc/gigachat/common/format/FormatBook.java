package com.github.groundbreakingmc.gigachat.common.format;

import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.gigachat.common.text.Template;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.gikymessage.TextFormatException;
import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import com.github.groundbreakingmc.mylib.config.Config;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * The formats of {@code formats.yml}: for each format, how every kind of message looks.
 *
 * <p>A format is how a player chooses to see messages: it sets the look of chat, private messages
 * and broadcasts together, so choosing another one changes them all at once. A format takes every
 * message it does not set
 * from the format it {@code extends}, {@code default} if none is named. A message may be one line
 * or a list of lines. Immutable: a reload builds a new book.
 */
public final class FormatBook {

    private static final String FILE = "formats.yml";
    private static final double VERSION = 1.0;
    /** The format of players who chose none, and of the console. */
    public static final String DEFAULT = "default";
    private static final String DESCRIPTION = "description";
    private static final String DELETE_BUTTON = "delete-button";
    /** The delete button of a format that sets none, its own or inherited. */
    private static final String DEFAULT_DELETE_BUTTON = "[&c✕ ](show:&cDelete this message)";

    /** Every format in file order, each with all its messages, inherited ones included. */
    private final Map<String, Map<String, String>> formats;
    /** The descriptions shown in the format list; not inherited. */
    private final Map<String, String> descriptions;
    /** The look of each format's delete button, compiled once; inherited like messages. */
    private final Map<String, Component> deleteButtons;
    private final List<String> command;
    /**
     * Compiled templates by placeholders and raw text, shared by every select of this load: channels
     * using the same messages compile them once, and warnings about them are given once.
     */
    private final Map<Placeholders<?>, Map<String, Template<?>>> compiled = new IdentityHashMap<>();

    private FormatBook(Map<String, Map<String, String>> formats, Map<String, String> descriptions,
                       Map<String, Component> deleteButtons, List<String> command) {
        this.formats = formats;
        this.descriptions = descriptions;
        this.deleteButtons = deleteButtons;
        this.command = command;
    }

    /**
     * Returns the names of the command that chooses a format.
     *
     * @return the command, then its aliases
     */
    public @NotNull List<String> command() {
        return this.command;
    }

    /**
     * Returns the names of all formats, in file order, {@code default} first or wherever it is written.
     *
     * @return the names
     */
    public @NotNull List<String> names() {
        return List.copyOf(this.formats.keySet());
    }

    /**
     * Returns a format's description for the format list.
     *
     * @param name the format
     * @return the raw description, empty when there is none
     */
    public @NotNull String description(@NotNull String name) {
        return this.descriptions.getOrDefault(name, "");
    }

    /**
     * Returns the look of each format's delete button, which takes the place of {@code {del}}.
     *
     * @return the button of every format, without its click, by format name
     */
    public @NotNull Map<String, Component> deleteButtons() {
        return this.deleteButtons;
    }

    /**
     * Loads {@code formats.yml}, creating it from the jar when missing.
     *
     * @param files the files of this reload
     * @return the formats
     * @throws ConfigException if the file has no {@code default} format or a format extends itself
     */
    public static @NotNull FormatBook load(@NotNull YamlFiles files) {
        final Config config = files.get(FILE, VERSION);
        final Config section = config.sectionOr("formats", null);
        if (section == null || section.sectionOr(DEFAULT, null) == null) {
            throw new ConfigException(FILE, "formats." + DEFAULT, "is missing");
        }

        final Map<String, Config> raw = new LinkedHashMap<>();
        for (final String name : section.keys(false)) {
            final Config format = section.sectionOr(name, null);
            if (format == null) throw new ConfigException(FILE, "formats." + name, "must be a section of messages");
            raw.put(name, format);
        }

        final Map<String, Map<String, String>> resolved = new LinkedHashMap<>();
        final Map<String, String> descriptions = new HashMap<>();
        final Map<String, Component> deleteButtons = new HashMap<>();
        for (final Map.Entry<String, Config> format : raw.entrySet()) {
            final Map<String, String> messages = resolve(format.getKey(), raw, new LinkedHashSet<>());
            resolved.put(format.getKey(), messages);
            descriptions.put(format.getKey(), format.getValue().strOr(DESCRIPTION, ""));
            final String button = messages.getOrDefault(DELETE_BUTTON, DEFAULT_DELETE_BUTTON);
            try {
                deleteButtons.put(format.getKey(), Text.of(button).render());
            } catch (TextFormatException e) {
                throw new ConfigException(FILE, "formats." + format.getKey() + '.' + DELETE_BUTTON, e.getMessage());
            }
        }
        return new FormatBook(resolved, Map.copyOf(descriptions), Map.copyOf(deleteButtons),
                List.copyOf(config.strListOr("command", List.of("chatformat"))));
    }

    private static Map<String, String> resolve(String name, Map<String, Config> raw, Set<String> visiting) {
        if (!visiting.add(name)) {
            throw new ConfigException(FILE, "formats." + name + ".extends", "formats extend each other in a circle: "
                    + String.join(" -> ", visiting) + " -> " + name);
        }
        final Config format = raw.get(name);
        final Map<String, String> messages = new HashMap<>();
        if (!name.equals(DEFAULT)) {
            final String parent = format.strOr("extends", DEFAULT);
            if (!raw.containsKey(parent)) {
                throw new ConfigException(FILE, "formats." + name + ".extends", "no format is named '" + parent + "'");
            }
            messages.putAll(resolve(parent, raw, visiting));
        }
        for (final String key : format.keys(false)) {
            if (key.equals("extends") || key.equals(DESCRIPTION)) continue;
            final String line = format.strOr(key, null);
            messages.put(key, line != null ? line : String.join("\n", format.strListOr(key, List.of())));
        }
        visiting.remove(name);
        return messages;
    }

    /**
     * Compiles one kind of message for every format.
     *
     * @param key          the message, such as {@code chat}
     * @param placeholders the placeholders of this kind of message
     * @param logger       receives warnings about unknown placeholders
     * @param <C>          the render context
     * @return the compiled message by format
     * @throws ConfigException if a format lacks the message or a template is broken
     */
    public <C> @NotNull FormatSelector<C> select(@NotNull String key, @NotNull Placeholders<C> placeholders,
                                                 @NotNull Logger logger) {
        return this.select(List.of(key), placeholders, logger);
    }

    /**
     * Compiles one kind of message for every format, each taking the first of the keys it has,
     * its own or inherited. A channel can so ask for {@code chat-staff} and still work with
     * formats that only define {@code chat}.
     *
     * @param keys         the messages to look for, in order, such as {@code [chat-staff, chat]}
     * @param placeholders the placeholders of this kind of message
     * @param logger       receives warnings about unknown placeholders
     * @param <C>          the render context
     * @return the compiled message by format
     * @throws ConfigException if a format has none of the keys or a template is broken
     */
    public <C> @NotNull FormatSelector<C> select(@NotNull List<String> keys, @NotNull Placeholders<C> placeholders,
                                                 @NotNull Logger logger) {
        // Formats that inherit a message share one compiled template, which also lets delivery
        // treat viewers of different formats with the same look as one.
        @SuppressWarnings({"unchecked", "rawtypes"}) // keyed by these placeholders, so every value is a Template<C>
        final Map<String, Template<C>> compiled = (Map) this.compiled.computeIfAbsent(placeholders, any -> new HashMap<>());
        final Map<String, Template<C>> byName = new HashMap<>();
        for (final Map.Entry<String, Map<String, String>> format : this.formats.entrySet()) {
            String key = null;
            for (final String candidate : keys) {
                if (format.getValue().containsKey(candidate)) {
                    key = candidate;
                    break;
                }
            }
            if (key == null) {
                throw new ConfigException(FILE, "formats." + format.getKey(), "has none of " + String.join(", ", keys));
            }
            final String path = "formats." + format.getKey() + '.' + key;
            final String raw = format.getValue().get(key);
            byName.put(format.getKey(), compiled.computeIfAbsent(raw, text -> compile(text, path, placeholders, logger)));
        }
        return new FormatSelector<>(byName, byName.get(DEFAULT));
    }

    private static <C> Template<C> compile(String raw, String path, Placeholders<C> placeholders, Logger logger) {
        try {
            return placeholders.compile(raw, warning -> logger.warning(FILE + ", '" + path + "': " + warning));
        } catch (TextFormatException e) {
            throw new ConfigException(FILE, path, e.getMessage());
        }
    }
}
