package com.github.groundbreakingmc.gigachat;

import com.github.groundbreakingmc.gigachat.chat.ChatView;
import com.github.groundbreakingmc.gigachat.chat.autoreply.AutoReplies;
import com.github.groundbreakingmc.gigachat.common.check.CheckResult;
import com.github.groundbreakingmc.gigachat.common.check.MessageCheck;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import com.github.groundbreakingmc.gigachat.common.filter.FilterLoader;
import com.github.groundbreakingmc.gigachat.common.player.MessageStyles;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.utils.sound.Sounds;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The files a new server gets must load, in every language: every template compiles, every
 * message a module reads exists, every filter a channel lists is defined.
 */
class DefaultFilesTest {

    private static final Logger LOGGER = Logger.getLogger("test");

    @TempDir
    Path folder;

    /** A server whose owner chose the language in setup.yml. */
    private Plugin installed(String language) {
        try {
            Files.writeString(this.folder.resolve("setup.yml"), "language: " + language + "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Stubs.plugin(this.folder.toFile());
    }

    @Test
    void aNewServerGetsOnlyTheSetupAndRunsOnTheEnglishFiles() {
        final Plugin plugin = Stubs.plugin(this.folder.toFile());
        final SharedConfigs configs = assertDoesNotThrow(() -> SharedConfigs.load(plugin, new FilterLoader(plugin, null)));
        assertTrue(Files.exists(this.folder.resolve("setup.yml")));
        assertFalse(Files.exists(this.folder.resolve("config.yml")));
        assertEquals("en", configs.config().strOr("language", null));
        assertFalse(configs.files().folder("channels", List.of("local.yml", "global.yml")).isEmpty());
        assertFalse(Files.exists(this.folder.resolve("channels")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "ru"})
    void theSetupCreatesTheFilesInItsLanguage(String language) {
        final Plugin plugin = this.installed(language);
        final SharedConfigs configs = SharedConfigs.load(plugin, new FilterLoader(plugin, null));
        assertFalse(Files.exists(this.folder.resolve("setup.yml")));
        assertTrue(Files.exists(this.folder.resolve("config.yml")));
        assertEquals(language, configs.config().strOr("language", null));
        // The next reload reads the language from config.yml.
        assertEquals(language, SharedConfigs.load(plugin, new FilterLoader(plugin, null)).config().strOr("language", null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "ru"})
    void theDefaultsLoad(String language) {
        final Plugin plugin = this.installed(language);
        final SharedConfigs configs = assertDoesNotThrow(() -> SharedConfigs.load(plugin, new FilterLoader(plugin, null)));
        assertTrue(Files.exists(this.folder.resolve("formats.yml")));

        final Placeholders<ChatView> chat = ChatView.placeholders(Stubs.noIntegrations(), false);
        for (final String key : List.of("chat", "chat-spy")) {
            assertDoesNotThrow(() -> configs.formats().select(key, chat, LOGGER), key);
        }
        assertDoesNotThrow(() -> configs.formats().select(List.of("chat-network", "chat"), chat, LOGGER));
        final Placeholders<Object> any = Placeholders.builder(Stubs.noIntegrations(), false).build();
        for (final String key : List.of("private-sent", "private-received", "social-spy", "private-console", "broadcast")) {
            assertDoesNotThrow(() -> configs.formats().select(key, any, LOGGER), key);
        }
        final Config everyFilter = Stubs.config("filters: [ chars, caps, spam, words, ads ]");
        assertDoesNotThrow(() -> configs.filters().select(everyFilter, "filters"));
        assertDoesNotThrow(() -> AutoReplies.load(configs.files(), LOGGER, Stubs.noIntegrations(), false));
        assertDoesNotThrow(() -> configs.files().get("chatgame.yml", 1.0));
        assertEquals(List.of("global.yml", "local.yml"),
                List.copyOf(configs.files().folder("channels", List.of("local.yml", "global.yml")).keySet()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "ru"})
    void theModuleFilesLoad(String language) {
        final Plugin plugin = Stubs.plugin(this.folder.toFile());
        final YamlFiles files = new YamlFiles(plugin, language);
        final List<String> names = List.of("chat.yml", "mentions.yml", "deletion.yml", "private-messages.yml",
                "announcements.yml", "broadcast.yml", "filters.yml", "protection.yml", "ignore.yml", "colors.yml",
                "sounds.yml", "placeholders.yml");
        for (final String name : names) {
            assertDoesNotThrow(() -> files.get(name, 1.0), name);
            assertTrue(Files.exists(this.folder.resolve(name)), name);
            // A backup means the jar's file has another config-version than its module expects.
            try (final var listed = Files.list(this.folder)) {
                assertTrue(listed.noneMatch(file -> file.getFileName().toString().startsWith("backup_")), name);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        final Config mentions = files.get("mentions.yml", 1.0);
        assertNotNull(MessageStyles.parse(mentions.strOr("color", "")));
        assertNotNull(Sounds.read(mentions, "sound"));
        assertFalse(mentions.strListOr("toggle-command", List.of()).isEmpty());
        assertFalse(files.get("deletion.yml", 1.0).strListOr("command", List.of()).isEmpty());
        final Config privateMessages = files.get("private-messages.yml", 1.0);
        assertNotNull(Sounds.read(privateMessages, "sound"));
        final SharedConfigs configs = SharedConfigs.load(this.installed(language), new FilterLoader(plugin, null));
        assertDoesNotThrow(() -> configs.filters().select(privateMessages, "filters"));
        final Config broadcast = files.get("broadcast.yml", 1.0);
        assertNotNull(Sounds.read(broadcast, "sound"));
        assertFalse(broadcast.strListOr("command", List.of()).isEmpty());
        assertFalse(files.get("protection.yml", 1.0).strListOr("allowed-commands", List.of()).isEmpty());
        assertDoesNotThrow(() -> MessageStyles.loadGroups(files.get("colors.yml", 1.0), "group-styles"));
        for (final String name : List.of("colors.yml", "channels/local.yml")) {
            final var groups = MessageStyles.loadGroups(this.example(language + '/' + name, "group-styles"), "group-styles");
            assertFalse(Objects.requireNonNull(groups).isEmpty(), name);
        }
        for (final String name : List.of("ignore.yml", "sounds.yml", "colors.yml")) {
            assertFalse(files.get(name, 1.0).strListOr("command", List.of()).isEmpty(), name);
        }
    }

    /** The codes are examples to read: as real codes they vanish, and a shadow stops older servers from loading. */
    @ParameterizedTest
    @ValueSource(strings = {"en", "ru"})
    void theChatColorHintShowsItsExamples(String language) {
        final Plugin plugin = this.installed(language);
        final SharedConfigs configs = SharedConfigs.load(plugin, new FilterLoader(plugin, null));
        final Component hint = configs.messageTexts().text("colors.invalid", Texts.single("value")).render("purpleish");
        final String shown = PlainTextComponentSerializer.plainText().serialize(hint);
        for (final String example : List.of("#ff8800", "#ff5555-#5555ff", "&l", "$#000000", "$#000000:80")) {
            assertTrue(shown.contains(example), shown);
        }
    }

    @Test
    void theDefaultAdsFilterTellsSentencesFromAddresses() {
        final Plugin plugin = this.installed("en");
        final SharedConfigs configs = SharedConfigs.load(plugin, new FilterLoader(plugin, null));
        final MessageCheck ads = configs.filters().select(Stubs.config("filters: [ ads ]"), "filters").getFirst();
        // A player of its own for every message: the third violation of one player runs a punishment.
        for (final String text : List.of("изи, gg", "ok, top", "1, 2, 3, 4")) {
            assertEquals(CheckResult.PASS, ads.check(Stubs.player(text), text), text);
        }
        for (final String text : List.of("join play.example.com", "play. example. com", "play . example , com",
                "ip 123.45.67.89:25565")) {
            assertInstanceOf(CheckResult.Deny.class, ads.check(Stubs.player(text), text), text);
        }
    }

    /** The commented example of a setting in a default file, read as YAML. */
    private Config example(String name, String key) {
        final List<String> lines;
        try (final InputStream in = DefaultFilesTest.class.getClassLoader().getResourceAsStream(name)) {
            lines = new String(Objects.requireNonNull(in, name).readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        final StringBuilder yaml = new StringBuilder();
        boolean inside = false;
        for (final String line : lines) {
            // Examples inside a section are indented with it.
            final String comment = line.stripLeading();
            if (comment.equals("# " + key + ":")) {
                inside = true;
            } else if (inside && !comment.startsWith("#   ")) {
                break;
            }
            if (inside) yaml.append(comment.substring(2)).append('\n');
        }
        assertTrue(inside, name + " has no example of " + key);
        return Stubs.config(yaml.toString());
    }
}
