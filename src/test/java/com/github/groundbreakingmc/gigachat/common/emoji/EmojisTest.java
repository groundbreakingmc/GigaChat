package com.github.groundbreakingmc.gigachat.common.emoji;

import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import com.github.groundbreakingmc.gigachat.Stubs;
import com.github.groundbreakingmc.gigachat.common.check.CheckResult;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

class EmojisTest {

    @TempDir
    Path folder;

    private Emojis emojis() throws IOException {
        Files.writeString(this.folder.resolve("emojis.yml"), """
                emojis:
                  ':heart:': '❤'
                  ':heart_eyes:': '😍'
                  '<3': '❤'
                  ':crown:':
                    text: '♛'
                    permission: 'gigachat.emoji.crown'
                config-version: 1.0
                """);
        return Emojis.load(new YamlFiles(Stubs.plugin(this.folder.toFile()), "en"));
    }

    private static String rewritten(CheckResult result) {
        return assertInstanceOf(CheckResult.Rewrite.class, result).text();
    }

    @Test
    void replacesCodesLongestFirst() throws IOException {
        final Emojis emojis = this.emojis();
        final Player player = Stubs.player("Steve");
        assertEquals("I ❤ you 😍", rewritten(emojis.check().check(player, "I :heart: you :heart_eyes:")));
        assertEquals("a ❤ b", rewritten(emojis.check().check(player, "a <3 b")));
    }

    @Test
    void permissionEmojisNeedTheirPermission() throws IOException {
        final Emojis emojis = this.emojis();
        assertSame(CheckResult.PASS, emojis.check().check(Stubs.player("Steve"), "king :crown:"));
        assertEquals("king ♛", rewritten(emojis.check().check(Stubs.player("Alex", "gigachat.emoji.crown"), "king :crown:")));
        assertEquals(List.of(":heart:", ":heart_eyes:", "<3"), emojis.codesFor(Stubs.player("Steve")));
    }
}
