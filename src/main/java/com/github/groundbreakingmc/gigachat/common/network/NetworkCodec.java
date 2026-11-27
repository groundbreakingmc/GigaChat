package com.github.groundbreakingmc.gigachat.common.network;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Turns network messages into bytes and back.
 *
 * <p>Every payload starts with the protocol version. A server reads only its own version, so
 * servers with different GigaChat versions ignore each other instead of misreading.
 */
final class NetworkCodec {

    /** Raise when the layout changes. */
    static final int PROTOCOL = 3;

    private static final byte CHAT = 1;
    private static final byte BROADCAST = 2;
    private static final byte DELETE = 3;

    private NetworkCodec() {
    }

    static byte[] encode(NetworkMessage message) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream(256);
        try (final DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(PROTOCOL);
            switch (message) {
                case NetworkMessage.Chat chat -> {
                    out.writeByte(CHAT);
                    writeUuid(out, chat.uuid());
                    out.writeUTF(chat.channel());
                    writeSender(out, chat.sender());
                    out.writeUTF(chat.text());
                }
                case NetworkMessage.Broadcast broadcast -> {
                    out.writeByte(BROADCAST);
                    writeUuid(out, broadcast.uuid());
                    out.writeBoolean(broadcast.sender() != null);
                    if (broadcast.sender() != null) writeSender(out, broadcast.sender());
                    else out.writeUTF(GsonComponentSerializer.gson().serialize(broadcast.consoleName()));
                    out.writeUTF(broadcast.text());
                }
                case NetworkMessage.Delete delete -> {
                    out.writeByte(DELETE);
                    writeUuid(out, delete.uuid());
                    out.writeUTF(delete.deletedBy());
                }
            }
        }
        return bytes.toByteArray();
    }

    /** Returns the message, or {@code null} if it is of another protocol version. */
    static @Nullable NetworkMessage decode(byte[] payload) throws IOException {
        try (final DataInputStream in = new DataInputStream(new ByteArrayInputStream(payload))) {
            if (in.readInt() != PROTOCOL) return null;
            return switch (in.readByte()) {
                case CHAT -> new NetworkMessage.Chat(readUuid(in), in.readUTF(), readSender(in), in.readUTF());
                case DELETE -> new NetworkMessage.Delete(readUuid(in), in.readUTF());
                case BROADCAST -> {
                    final UUID uuid = readUuid(in);
                    final boolean player = in.readBoolean();
                    final RemoteSender sender = player ? readSender(in) : null;
                    yield new NetworkMessage.Broadcast(uuid, sender, player ? Component.empty() : GsonComponentSerializer.gson().deserialize(in.readUTF()), in.readUTF());
                }
                default -> null;
            };
        }
    }

    private static void writeUuid(DataOutputStream out, UUID uuid) throws IOException {
        out.writeLong(uuid.getMostSignificantBits());
        out.writeLong(uuid.getLeastSignificantBits());
    }

    private static UUID readUuid(DataInputStream in) throws IOException {
        return new UUID(in.readLong(), in.readLong());
    }

    private static void writeSender(DataOutputStream out, RemoteSender sender) throws IOException {
        writeUuid(out, sender.id());
        out.writeUTF(sender.name());
        out.writeShort(sender.values().size());
        for (final Map.Entry<String, Component> value : sender.values().entrySet()) {
            out.writeUTF(value.getKey());
            out.writeUTF(GsonComponentSerializer.gson().serialize(value.getValue()));
        }
        out.writeUTF(sender.colors());
        out.writeBoolean(sender.links());
        out.writeUTF(sender.style());
    }

    private static RemoteSender readSender(DataInputStream in) throws IOException {
        final UUID id = readUuid(in);
        final String name = in.readUTF();
        final int count = in.readUnsignedShort();
        final Map<String, Component> values = new HashMap<>(count);
        for (int i = 0; i < count; i++) {
            values.put(in.readUTF(), GsonComponentSerializer.gson().deserialize(in.readUTF()));
        }
        return new RemoteSender(id, name, Map.copyOf(values), in.readUTF(), in.readBoolean(), in.readUTF());
    }
}
