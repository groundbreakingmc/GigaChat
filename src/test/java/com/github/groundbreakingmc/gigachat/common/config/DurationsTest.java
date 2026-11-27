package com.github.groundbreakingmc.gigachat.common.config;

import com.github.groundbreakingmc.mylib.config.Config;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DurationsTest {

    @TempDir
    Path folder;

    private Config yaml(String text) throws IOException {
        final Path file = this.folder.resolve("times.yml");
        Files.writeString(file, text);
        return YamlFiles.load(file.toFile());
    }

    @Test
    void everyUnitBecomesMilliseconds() throws IOException {
        final Config config = this.yaml("a: 500ms\nb: 5s\nc: 1.5s\nd: 2m\ne: 0\n");
        assertEquals(500, Durations.millis(config, "times.yml", "a", "0"));
        assertEquals(5_000, Durations.millis(config, "times.yml", "b", "0"));
        assertEquals(1_500, Durations.millis(config, "times.yml", "c", "0"));
        assertEquals(120_000, Durations.millis(config, "times.yml", "d", "0"));
        assertEquals(0, Durations.millis(config, "times.yml", "e", "5s"));
        assertEquals(5_000, Durations.millis(config, "times.yml", "missing", "5s"));
    }

    @Test
    void aNumberWithoutUnitIsAnError() throws IOException {
        final Config config = this.yaml("a: 1000\nb: 5 sec\n");
        assertThrows(ConfigException.class, () -> Durations.millis(config, "times.yml", "a", "0"));
        assertThrows(ConfigException.class, () -> Durations.millis(config, "times.yml", "b", "0"));
    }
}
