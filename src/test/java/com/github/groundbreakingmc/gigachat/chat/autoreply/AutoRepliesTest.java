package com.github.groundbreakingmc.gigachat.chat.autoreply;

import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import java.util.logging.Logger;
import com.github.groundbreakingmc.gigachat.Stubs;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoRepliesTest {

    @TempDir
    Path folder;

    private AutoReplies replies() throws IOException {
        Files.writeString(this.folder.resolve("autoreplies.yml"), """
                replies:
                  - match: '\\b(?:ip|айпи)\\b'
                    to: sender
                    hide-message: true
                    cooldown: 60s
                    reply: 'Address: play.example.com'
                  - match: 'discord'
                    to: everyone
                    reply: 'Discord: example'
                config-version: 1.0
                """);
        return AutoReplies.load(new YamlFiles(Stubs.plugin(this.folder.toFile()), "en"), Logger.getLogger("test"),
                Stubs.noIntegrations(), false);
    }

    @Test
    void matchesCyrillicWordsBetweenBoundaries() throws IOException {
        final AutoReplies.Reply reply = this.replies().match(Stubs.player("Steve"), "какой АЙПИ сервера?");
        assertNotNull(reply);
        assertEquals("Address: play.example.com", PlainTextComponentSerializer.plainText().serialize(reply.message()));
        assertTrue(reply.hideMessage());
    }

    @Test
    void wordBoundariesStillHold() throws IOException {
        assertNull(this.replies().match(Stubs.player("Steve"), "zip files"));
    }

    @Test
    void aReplyToTheAuthorCoolsDownPerAuthor() throws IOException {
        final AutoReplies replies = this.replies();
        final Player steve = Stubs.player("Steve");
        assertNotNull(replies.match(steve, "ip?"));
        assertNull(replies.match(steve, "ip?"));
        assertNotNull(replies.match(Stubs.player("Alex"), "ip?"));
    }

    @Test
    void repliesWithoutCooldownAlwaysAnswer() throws IOException {
        final AutoReplies replies = this.replies();
        final AutoReplies.Reply first = replies.match(Stubs.player("Steve"), "join our discord");
        assertNotNull(first);
        assertTrue(first.toEveryone());
        assertNotNull(replies.match(Stubs.player("Steve"), "discord again"));
    }
}
