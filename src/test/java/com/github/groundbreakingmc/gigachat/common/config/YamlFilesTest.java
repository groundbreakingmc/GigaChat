package com.github.groundbreakingmc.gigachat.common.config;

import com.github.groundbreakingmc.gigachat.Stubs;
import com.github.groundbreakingmc.mylib.config.exception.ConfigException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YamlFilesTest {

    @TempDir
    Path folder;

    @Test
    void aBrokenFileStopsLoadingAndStaysAsItIs() throws IOException {
        final String broken = "text: \"a \\[ b\"\n";
        final Path file = this.folder.resolve("chat.yml");
        Files.writeString(file, broken);
        final YamlFiles files = new YamlFiles(Stubs.plugin(this.folder.toFile()), "en");
        final ConfigException failure = assertThrows(ConfigException.class, () -> files.get("chat.yml", 1.0));
        assertTrue(failure.getMessage().startsWith("chat.yml: "), failure.getMessage());
        assertEquals(broken, Files.readString(file));
    }

    @Test
    void anUnknownLanguageStopsLoading() throws IOException {
        Files.writeString(this.folder.resolve("setup.yml"), "language: xx\n");
        final ConfigException failure = assertThrows(ConfigException.class,
                () -> YamlFiles.open(Stubs.plugin(this.folder.toFile())));
        assertEquals("setup.yml, 'language': must be one of en, ru, got 'xx'", failure.getMessage());
        assertTrue(Files.exists(this.folder.resolve("setup.yml")));
    }
}
