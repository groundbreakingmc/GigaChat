package com.github.groundbreakingmc.gigachat.common.network;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NetworkCodecTest {

    private static final RemoteSender SENDER = new RemoteSender(UUID.randomUUID(), "Steve",
            Map.of("prefix", Component.text("[VIP] ", NamedTextColor.GOLD), "name", Component.text("Steve")),
            "abc#", true, "gold bold");

    @Test
    void chatSurvivesTheRoundTrip() throws IOException {
        final NetworkMessage.Chat chat = new NetworkMessage.Chat(UUID.randomUUID(), "global", SENDER, "hello there");
        assertEquals(chat, NetworkCodec.decode(NetworkCodec.encode(chat)));
    }

    @Test
    void broadcastsSurviveWithAndWithoutSender() throws IOException {
        final NetworkMessage.Broadcast fromPlayer = new NetworkMessage.Broadcast(UUID.randomUUID(), SENDER, Component.empty(), "server restart soon");
        final NetworkMessage.Broadcast fromConsole = new NetworkMessage.Broadcast(UUID.randomUUID(), null, Component.text("Server"), "hello");
        assertEquals(fromPlayer, NetworkCodec.decode(NetworkCodec.encode(fromPlayer)));
        assertEquals(fromConsole, NetworkCodec.decode(NetworkCodec.encode(fromConsole)));
    }

    @Test
    void deletionsSurviveTheRoundTrip() throws IOException {
        final NetworkMessage.Delete delete = new NetworkMessage.Delete(UUID.randomUUID(), "Moderator");
        assertEquals(delete, NetworkCodec.decode(NetworkCodec.encode(delete)));
    }

    @Test
    void anotherProtocolVersionIsIgnored() throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (final DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(NetworkCodec.PROTOCOL + 1);
            out.writeByte(1);
        }
        assertNull(NetworkCodec.decode(bytes.toByteArray()));
    }
}
