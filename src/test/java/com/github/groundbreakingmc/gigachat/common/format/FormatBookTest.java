package com.github.groundbreakingmc.gigachat.common.format;

import com.github.groundbreakingmc.gigachat.Stubs;
import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.mylib.config.exception.ConfigException;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FormatBookTest {

    private static final Placeholders<String> MESSAGE = Placeholders.<String>builder(Stubs.noIntegrations(), false)
            .own("message", (text, value) -> value.text(text))
            .build();
    private static final Logger LOGGER = Logger.getLogger("test");

    @TempDir
    Path folder;

    private FormatBook book(String formats) throws IOException {
        Files.writeString(this.folder.resolve("formats.yml"), "formats:\n" + formats + "\nconfig-version: 1.0\n");
        return FormatBook.load(new YamlFiles(Stubs.plugin(this.folder.toFile()), "en"));
    }

    private static String render(FormatSelector<String> selector, String format) {
        return PlainTextComponentSerializer.plainText().serialize(selector.get(format).text().render("hi"));
    }

    @Test
    void aFormatInheritsWhatItDoesNotSet() throws IOException {
        final FormatBook book = this.book("""
                  default:
                    chat: 'D {message}'
                    broadcast: ['line one', 'line two']
                  vip:
                    description: '&6Gold'
                    chat: 'V {message}'
                  admin:
                    extends: vip
                """);
        final FormatSelector<String> broadcast = book.select("broadcast", MESSAGE, LOGGER);
        assertEquals("line one\\nline two", render(broadcast, "admin").replace("\n", "\\n"));
        assertEquals("V hi", render(book.select("chat", MESSAGE, LOGGER), "admin"));
        assertEquals(List.of("default", "vip", "admin"), book.names());
        assertEquals("&6Gold", book.description("vip"));
        assertEquals("", book.description("admin"));
    }

    @Test
    void deleteButtonsAreInheritedAndHaveADefault() throws IOException {
        final FormatBook book = this.book("""
                  default:
                    chat: '{message}'
                  vip:
                    delete-button: '&cX'
                  admin:
                    extends: vip
                """);
        final var plain = PlainTextComponentSerializer.plainText();
        assertEquals("✕ ", plain.serialize(book.deleteButtons().get("default")));
        assertEquals("X", plain.serialize(book.deleteButtons().get("vip")));
        assertEquals("X", plain.serialize(book.deleteButtons().get("admin")));
    }

    @Test
    void sharedRawTextIsCompiledOnce() throws IOException {
        final FormatBook book = this.book("""
                  default:
                    chat: 'D {message}'
                  vip: {}
                """);
        final FormatSelector<String> chat = book.select("chat", MESSAGE, LOGGER);
        assertSame(chat.get("default"), chat.get("vip"));
    }

    @Test
    void unknownOrMissingFormatsFallBackToDefault() throws IOException {
        final FormatSelector<String> chat = this.book("""
                  default:
                    chat: 'D {message}'
                """).select("chat", MESSAGE, LOGGER);
        assertEquals("D hi", render(chat, null));
        assertEquals("D hi", render(chat, "removed"));
    }

    @Test
    void aChainOfKeysUsesTheFirstEachFormatHas() throws IOException {
        final FormatBook book = this.book("""
                  default:
                    chat: 'D {message}'
                  staff:
                    chat-staff: 'S {message}'
                """);
        final FormatSelector<String> selector = book.select(List.of("chat-staff", "chat"), MESSAGE, LOGGER);
        assertEquals("D hi", render(selector, "default"));
        assertEquals("S hi", render(selector, "staff"));
        assertThrows(ConfigException.class, () -> book.select("chat-staff", MESSAGE, LOGGER));
    }

    @Test
    void circlesAndUnknownParentsAreErrors() {
        assertThrows(ConfigException.class, () -> this.book("""
                  default:
                    chat: 'D'
                  a:
                    extends: b
                  b:
                    extends: a
                """));
        assertThrows(ConfigException.class, () -> this.book("""
                  default:
                    chat: 'D'
                  a:
                    extends: nowhere
                """));
        assertThrows(ConfigException.class, () -> this.book("""
                  vip:
                    chat: 'V'
                """));
    }
}
