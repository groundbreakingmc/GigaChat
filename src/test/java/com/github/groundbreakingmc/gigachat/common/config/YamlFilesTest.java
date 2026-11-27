package com.github.groundbreakingmc.gigachat.common.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YamlFilesTest {

    @Test
    void invalidYamlStopsLoading(@TempDir Path folder) throws IOException {
        final Path file = folder.resolve("broken.yml");
        Files.writeString(file, "text: \"a \\[ b\"\n");
        final ConfigException failure = assertThrows(ConfigException.class, () -> YamlFiles.load(file.toFile()));
        assertTrue(failure.getMessage().startsWith("broken.yml: is not valid YAML"), failure.getMessage());
    }

    @Test
    void validYamlLoads(@TempDir Path folder) throws IOException {
        final Path file = folder.resolve("fine.yml");
        Files.writeString(file, "text: \"a \\\\[ b\"\n");
        assertEquals("a \\[ b", YamlFiles.load(file.toFile()).strOr("text", null));
    }
}
