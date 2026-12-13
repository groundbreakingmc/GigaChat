package com.github.groundbreakingmc.gigachat.common.delivery;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Sends messages as packets that PacketEvents encodes once per batch.
 *
 * <p>The server encodes a chat packet again for every recipient: the component becomes a whole
 * NBT tree each time. Here each component of a batch is encoded once, and the same bytes are
 * written to everyone who gets it. Packets are written past PacketEvents' listeners, so plugins
 * that rewrite system chat packets do not see these.
 *
 * <p>Falls back to the server's API for players PacketEvents does not know yet or who are not in
 * the play state, such as during reconfiguration.
 *
 * <p>Only loaded when PacketEvents is installed.
 */
public final class PacketDelivery implements MessageDelivery {

    @Override
    public @NotNull Batch batch() {
        return new PacketBatch();
    }

    @Override
    public void sendPacket(@NotNull Player player, byte @NotNull [] packet) {
        final User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        if (user == null || user.getEncoderState() != ConnectionState.PLAY) return;
        PacketEvents.getAPI().getProtocolManager().sendPacketSilently(user.getChannel(), Unpooled.wrappedBuffer(packet));
    }

    /** Returns the packet as PacketEvents sends it: native packet id, then content. */
    private static ByteBuf encode(Component component) {
        final var wrapper = new WrapperPlayServerSystemChatMessage(false, component);
        final ByteBuf buffer = Unpooled.buffer();
        try {
            wrapper.buffer = buffer;
            wrapper.writeVarInt(wrapper.getNativePacketId());
            wrapper.write();
            return buffer;
        } catch (RuntimeException e) {
            buffer.release();
            throw e;
        } finally {
            wrapper.buffer = null;
        }
    }

    /** Keeps each component's packet until the batch is closed. */
    private static final class PacketBatch implements Batch {

        /** Components shared by many recipients are the same instance, so each is encoded once. */
        private final Map<Component, ByteBuf> encoded = new IdentityHashMap<>(4);

        @Override
        public void send(@NotNull Player player, @NotNull Component message) {
            final User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
            if (user == null || user.getEncoderState() != ConnectionState.PLAY) {
                // Not in the play state yet, such as during reconfiguration: the server queues it.
                player.sendMessage(message);
                return;
            }
            final ByteBuf bytes = this.encoded.computeIfAbsent(message, PacketDelivery::encode);
            // Each write gets its own view of the shared bytes; the pipeline releases it once sent.
            PacketEvents.getAPI().getProtocolManager().sendPacketSilently(user.getChannel(), bytes.retainedDuplicate());
        }

        @Override
        public void close() {
            for (final ByteBuf bytes : this.encoded.values()) {
                bytes.release();
            }
            this.encoded.clear();
        }
    }
}
