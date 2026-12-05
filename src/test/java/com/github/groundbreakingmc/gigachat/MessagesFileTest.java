package com.github.groundbreakingmc.gigachat;

import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every message written in messages.yml must be reachable by its path once YAML reads it: a key
 * such as {@code off} or {@code yes} is read as a boolean and the message is lost. Every file of
 * every language must have exactly the keys of the English one.
 */
class MessagesFileTest {

    private static final Pattern SECTION = Pattern.compile("^([a-z-]+):\\s*$");
    private static final Pattern KEY = Pattern.compile("^ {2}([a-z-]+):");
    private static final List<String> FILES = List.of("announcements.yml", "autoreplies.yml", "broadcast.yml",
            "chat.yml", "chatgame.yml", "colors.yml", "config.yml", "deletion.yml", "emojis.yml", "filters.yml",
            "formats.yml", "ignore.yml", "mentions.yml", "messages.yml", "placeholders.yml", "private-messages.yml",
            "protection.yml", "sounds.yml", "channels/global.yml", "channels/local.yml");

    private static String file(String path) throws IOException {
        try (final InputStream in = MessagesFileTest.class.getClassLoader().getResourceAsStream(path)) {
            return new String(Objects.requireNonNull(in, path).readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** The section.key paths as written, not as YAML reads them. */
    private static Set<String> writtenKeys(List<String> lines) {
        final Set<String> keys = new LinkedHashSet<>();
        String section = null;
        for (final String line : lines) {
            final Matcher sectionMatch = SECTION.matcher(line);
            if (sectionMatch.matches()) {
                section = sectionMatch.group(1);
                continue;
            }
            final Matcher keyMatch = KEY.matcher(line);
            if (keyMatch.find() && section != null) keys.add(section + '.' + keyMatch.group(1));
        }
        return keys;
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "ru"})
    void everyMessageIsReadable(String language) throws IOException {
        final String text = file(language + "/messages.yml");
        final Set<String> keys = writtenKeys(text.lines().toList());
        assertTrue(keys.size() > 50, "the key scan found the messages");
        final YamlConfiguration parsed = YamlConfiguration.loadConfiguration(new StringReader(text));
        for (final String key : keys) {
            assertTrue(parsed.isString(key), language + ": " + key + " is not readable as a message");
        }
    }

    @Test
    void everyLanguageHasTheEnglishKeys() throws IOException {
        for (final String language : YamlFiles.LANGUAGES) {
            for (final String name : FILES) {
                final Set<String> english = YamlConfiguration.loadConfiguration(new StringReader(file("en/" + name))).getKeys(true);
                final Set<String> translated = YamlConfiguration.loadConfiguration(new StringReader(file(language + '/' + name))).getKeys(true);
                assertEquals(english, translated, language + '/' + name);
            }
        }
    }
}
