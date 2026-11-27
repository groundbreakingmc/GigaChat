package com.github.groundbreakingmc.gigachat;

import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import com.github.groundbreakingmc.gikymessage.ResolverFactory;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.gikymessage.TextFormatException;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every text players see in the default files compiles with GikyMessage, in every language: a
 * mistake such as an unquoted comma in {@code show:} stops the loading.
 */
class TemplatesCompileTest {

    /** Any placeholder resolves, so only the syntax is checked. */
    private static final ResolverFactory<Void> ANY = key -> (context, value) -> value.text("x");

    /** The files and the keys that hold texts; an empty list means every string of the file. */
    private static final Map<String, List<String>> TEXTS = Map.of(
            "messages.yml", List.of(),
            "formats.yml", List.of(),
            "announcements.yml", List.of("text"),
            "autoreplies.yml", List.of("reply"),
            "chatgame.yml", List.of("question"),
            "filters.yml", List.of("message"),
            "channels/local.yml", List.of("display-name", "prefix"),
            "channels/global.yml", List.of("display-name", "prefix"));

    @Test
    void everyTextCompiles() throws IOException {
        final List<String> broken = new ArrayList<>();
        for (final String language : YamlFiles.LANGUAGES) {
            for (final Map.Entry<String, List<String>> file : TEXTS.entrySet()) {
                final String path = language + '/' + file.getKey();
                this.check(path, yaml(path), "", file.getValue(), broken);
            }
        }
        assertEquals(List.of(), broken);
    }

    private void check(String file, Object node, String path, List<String> keys, List<String> broken) {
        if (node instanceof ConfigurationSection section) {
            for (final String key : section.getKeys(false)) {
                this.check(file, section.get(key), path.isEmpty() ? key : path + '.' + key, keys, broken);
            }
        } else if (node instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) this.check(file, list.get(i), path + '[' + i + ']', keys, broken);
        } else if (node instanceof Map<?, ?> map) {
            for (final Map.Entry<?, ?> entry : map.entrySet()) {
                this.check(file, entry.getValue(), path + '.' + entry.getKey(), keys, broken);
            }
        } else if (node instanceof String text && wanted(path, keys)) {
            try {
                Text.of(text, ANY);
            } catch (TextFormatException e) {
                broken.add(file + ", " + path + ": " + e.getMessage());
            }
        }
    }

    private static boolean wanted(String path, List<String> keys) {
        if (keys.isEmpty()) return !path.equals("config-version");
        final String key = path.substring(path.lastIndexOf('.') + 1);
        return keys.contains(key);
    }

    private static YamlConfiguration yaml(String path) throws IOException {
        try (final InputStream in = TemplatesCompileTest.class.getClassLoader().getResourceAsStream(path)) {
            return YamlConfiguration.loadConfiguration(new InputStreamReader(Objects.requireNonNull(in, path),
                    StandardCharsets.UTF_8));
        }
    }
}
