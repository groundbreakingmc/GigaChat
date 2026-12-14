package com.github.groundbreakingmc.gigachat.common.delivery;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.protocol.ProtocolManager;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.EventLoop;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;

/**
 * Sends messages as packets that PacketEvents encodes once per batch.
 *
 * <p>The server encodes a chat packet again for every recipient: the component becomes a whole
 * NBT tree each time. Here each component of a batch is encoded once, and the same bytes are
 * written to everyone who gets it. Packets are written past PacketEvents' listeners, so plugins
 * that rewrite system chat packets do not see these.
 *
 * <p>A batch writes its packets when it is closed, with one task on each event loop for all the
 * players of that loop: a task handed over from another thread may have to wake the loop up.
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

    /** Writes the packets of one event loop's players, then flushes each of them once. */
    private static void write(List<Write> writes) {
        final ProtocolManager protocol = PacketEvents.getAPI().getProtocolManager();
        for (final Write write : writes) {
            protocol.writePacketSilently(write.channel(), write.bytes());
        }
        for (final Write write : writes) {
            write.channel().flush();
        }
    }

    /** Keeps each component's packet and the writes of each event loop until the batch is closed. */
    private static final class PacketBatch implements Batch {

        /** Components shared by many recipients are the same instance, so each is encoded once. */
        private final Map<Component, ByteBuf> encoded = new IdentityHashMap<>(4);
        private final Map<EventLoop, List<Write>> writes = new IdentityHashMap<>(4);

        @Override
        public void send(@NotNull Player player, @NotNull Component message) {
            final User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
            if (user == null || user.getEncoderState() != ConnectionState.PLAY) {
                // Not in the play state yet, such as during reconfiguration: the server queues it.
                player.sendMessage(message);
                return;
            }
            final ByteBuf bytes = this.encoded.computeIfAbsent(message, PacketDelivery::encode);
            final Channel channel = (Channel) user.getChannel();
            // Each write gets its own view of the shared bytes; the pipeline releases it once sent.
            this.writes.computeIfAbsent(channel.eventLoop(), loop -> new ArrayList<>())
                    .add(new Write(channel, bytes.retainedDuplicate()));
        }

        @Override
        public void close() {
            for (final Map.Entry<EventLoop, List<Write>> loop : this.writes.entrySet()) {
                final List<Write> writes = loop.getValue();
                try {
                    loop.getKey().execute(() -> write(writes));
                } catch (RejectedExecutionException e) {
                    // The server is stopping: the loop takes no more tasks, and nobody will get these.
                    writes.forEach(write -> write.bytes().release());
                }
            }
            this.writes.clear();
            for (final ByteBuf bytes : this.encoded.values()) {
                bytes.release();
            }
            this.encoded.clear();
        }
    }

    /** One packet for one player's connection. */
    private record Write(Channel channel, ByteBuf bytes) {
    }
}
