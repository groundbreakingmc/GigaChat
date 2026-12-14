package com.github.groundbreakingmc.gigachat.common.delivery;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.protocol.ProtocolManager;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.EventLoop;
import net.kyori.adventure.text.Component;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
 * <p>With {@link SharedCompression}, a packet is also compressed once for everyone whose
 * connection would compress it.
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

    private final @Nullable SharedCompression compression;

    /**
     * Creates a delivery.
     *
     * @param server       the server, whose compression threshold the packets follow
     * @param compressOnce whether to compress each packet of a batch once for everyone, on servers
     *                     that compress packets with a known handler
     */
    public PacketDelivery(@NotNull Server server, boolean compressOnce) {
        this.compression = compressOnce ? SharedCompression.find(server) : null;
    }

    @Override
    public @NotNull Batch batch() {
        return new PacketBatch(this.compression);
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

    /**
     * Writes the packets of one event loop's players, then flushes each of them once. A compressed
     * frame goes right after the connection's compression handler; a connection without it gets
     * the packet where PacketEvents writes packets.
     */
    private static void write(List<Write> writes, @Nullable SharedCompression compression) {
        final ProtocolManager protocol = PacketEvents.getAPI().getProtocolManager();
        for (final Write write : writes) {
            final ChannelHandlerContext compressor = compression != null && write.frame() != null
                    ? compression.compressor(write.channel())
                    : null;
            if (compressor != null) {
                compressor.write(write.frame());
                write.packet().release();
            } else {
                protocol.writePacketSilently(write.channel(), write.packet());
                if (write.frame() != null) write.frame().release();
            }
        }
        for (final Write write : writes) {
            write.channel().flush();
        }
    }

    /** Keeps each component's packet and the writes of each event loop until the batch is closed. */
    private static final class PacketBatch implements Batch {

        private final @Nullable SharedCompression compression;
        /** Components shared by many recipients are the same instance, so each is encoded once. */
        private final Map<Component, ByteBuf> encoded = new IdentityHashMap<>(4);
        /** The same packets, compressed once for the connections that would compress them. */
        private final Map<Component, ByteBuf> compressed = new IdentityHashMap<>(4);
        private final Map<EventLoop, List<Write>> writes = new IdentityHashMap<>(4);

        PacketBatch(@Nullable SharedCompression compression) {
            this.compression = compression;
        }

        @Override
        public void send(@NotNull Player player, @NotNull Component message) {
            final User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
            if (user == null || user.getEncoderState() != ConnectionState.PLAY) {
                // Not in the play state yet, such as during reconfiguration: the server queues it.
                player.sendMessage(message);
                return;
            }
            final ByteBuf packet = this.encoded.computeIfAbsent(message, PacketDelivery::encode);
            final ByteBuf frame = this.compression != null && this.compression.appliesTo(user, packet.readableBytes())
                    ? this.compressed.computeIfAbsent(message, ignored -> this.compression.compress(packet))
                    : null;
            final Channel channel = (Channel) user.getChannel();
            // Each write gets its own views of the shared bytes; the pipeline releases the one written.
            this.writes.computeIfAbsent(channel.eventLoop(), loop -> new ArrayList<>())
                    .add(new Write(channel, packet.retainedDuplicate(), frame == null ? null : frame.retainedDuplicate()));
        }

        @Override
        public void close() {
            for (final Map.Entry<EventLoop, List<Write>> loop : this.writes.entrySet()) {
                final List<Write> writes = loop.getValue();
                try {
                    loop.getKey().execute(() -> write(writes, this.compression));
                } catch (RejectedExecutionException e) {
                    // The server is stopping: the loop takes no more tasks, and nobody will get these.
                    writes.forEach(Write::release);
                }
            }
            this.writes.clear();
            for (final ByteBuf bytes : this.encoded.values()) {
                bytes.release();
            }
            this.encoded.clear();
            for (final ByteBuf bytes : this.compressed.values()) {
                bytes.release();
            }
            this.compressed.clear();
        }
    }

    /**
     * One packet for one player's connection.
     *
     * @param packet the packet as PacketEvents encoded it
     * @param frame  the packet compressed once for everyone, for a player who may get it;
     *               otherwise {@code null}
     */
    private record Write(Channel channel, ByteBuf packet, @Nullable ByteBuf frame) {

        /** Frees the views of a write that is not made. */
        void release() {
            this.packet.release();
            if (this.frame != null) this.frame.release();
        }
    }
}
