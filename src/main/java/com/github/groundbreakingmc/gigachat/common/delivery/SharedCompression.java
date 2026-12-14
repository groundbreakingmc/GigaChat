package com.github.groundbreakingmc.gigachat.common.delivery;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.netty.buffer.ByteBufHelper;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import org.bukkit.Server;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.zip.Deflater;

/**
 * Compresses a packet once for everyone who gets it. Each player's event loop writes the frame
 * right after the player's compression handler, so the server does not compress it again.
 *
 * <p>A frame follows the rule of the server's {@code compress} handler: a packet at least as long
 * as the server's {@code network-compression-threshold} is compressed, a shorter one stays with
 * that handler. Every compressed connection of the server has this threshold. Velocity and
 * BungeeCord forks such as NullCordX disconnect a player whose frame breaks the rule. Any
 * compression level reads the same on the other side.
 *
 * <p>Works with the server's own handler, {@code net.minecraft.network.CompressionEncoder}, where
 * the server keeps Mojang's names at runtime: Paper 1.20.5 and newer, and its forks. Only players
 * on the server's version get these frames: ViaVersion translates packets for other versions
 * before they are compressed.
 *
 * <p>Only loaded when PacketEvents is installed.
 */
final class SharedCompression {

    /** The name the server gives the compression handler of each connection. */
    private static final String HANDLER = "compress";

    private final int threshold;
    private final Class<?> encoder;
    private final ClientVersion serverVersion;
    /** One deflater per sending thread, at zlib's default level, which is the server's default too. */
    private final ThreadLocal<Deflater> deflaters = ThreadLocal.withInitial(Deflater::new);

    private SharedCompression(int threshold, Class<?> encoder) {
        this.threshold = threshold;
        this.encoder = encoder;
        this.serverVersion = PacketEvents.getAPI().getServerManager().getVersion().toClientVersion();
    }

    /**
     * Finds the server's compression threshold and handler.
     *
     * @param server the server
     * @return the compression, or {@code null} when the server does not compress packets or its
     *         handler is not known, such as on Paper before 1.20.5
     */
    static @Nullable SharedCompression find(@NotNull Server server) {
        try {
            final Object minecraft = server.getClass().getMethod("getServer").invoke(server);
            final int threshold = (int) minecraft.getClass().getMethod("getCompressionThreshold").invoke(minecraft);
            if (threshold < 0) return null;
            return new SharedCompression(threshold, Class.forName("net.minecraft.network.CompressionEncoder"));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /**
     * Tells whether a player gets a packet compressed here: the player's client has the server's
     * version, and the packet is at least as long as the threshold.
     *
     * @param user   the player
     * @param length the length of the packet
     * @return {@code true} if the packet should be {@linkplain #compress compressed} for the player
     */
    boolean appliesTo(@NotNull User user, int length) {
        return length >= this.threshold && user.getClientVersion() == this.serverVersion;
    }

    /**
     * Returns the server's compression handler of a connection. Call it on the connection's event
     * loop, where looking through the pipeline is cheap.
     *
     * @param channel the player's connection
     * @return the handler to write compressed frames after, or {@code null} if the server's handler
     *         does not compress this connection
     */
    @Nullable ChannelHandlerContext compressor(@NotNull Channel channel) {
        final ChannelHandlerContext context = channel.pipeline().context(HANDLER);
        return context != null && this.encoder.isInstance(context.handler()) ? context : null;
    }

    /**
     * Compresses a packet the way the server's handler does: the length of the packet, then the
     * packet in zlib.
     *
     * @param packet the packet, native id first
     * @return a new frame
     */
    @NotNull ByteBuf compress(@NotNull ByteBuf packet) {
        final ByteBuf frame = Unpooled.buffer(packet.readableBytes() + 16);
        ByteBufHelper.writeVarInt(frame, packet.readableBytes());
        final Deflater deflater = this.deflaters.get();
        try {
            deflater.setInput(packet.nioBuffer());
            deflater.finish();
            while (!deflater.finished()) {
                frame.ensureWritable(256);
                final int written = deflater.deflate(frame.nioBuffer(frame.writerIndex(), frame.writableBytes()));
                frame.writerIndex(frame.writerIndex() + written);
            }
            return frame;
        } finally {
            deflater.reset();
        }
    }
}
