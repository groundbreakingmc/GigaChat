package com.github.groundbreakingmc.gigachat.chat.delivery;

import com.github.groundbreakingmc.gigachat.chat.ChatLine;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.protocol.ProtocolManager;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sends messages as packets that PacketEvents encodes once per format.
 *
 * <p>The server encodes a chat packet again for every recipient: the component becomes a whole
 * NBT tree each time. Here each format the recipients chose is rendered and encoded once, and the
 * same bytes are written to everyone who sees it. Packets are written past
 * PacketEvents' listeners, so plugins that rewrite system chat packets do not see these.
 *
 * <p>Falls back to the server's API for players PacketEvents does not know yet or who are not in
 * the play state, such as during reconfiguration.
 *
 * <p>Only loaded when PacketEvents is installed.
 */
public final class PacketDelivery implements MessageDelivery {

    private final FormatChoice formats;

    /**
     * Creates the delivery.
     *
     * @param formats which format each recipient sees messages in
     */
    public PacketDelivery(@NotNull FormatChoice formats) {
        this.formats = formats;
    }

    @Override
    public void deliver(@NotNull ChatLine line, @NotNull List<Player> recipients, @Nullable MessageDeletion deletion) {
        final ProtocolManager protocol = PacketEvents.getAPI().getProtocolManager();
        final RecipientViews views = new RecipientViews(line, this.formats, deletion);
        // Views shared by many recipients are the same instance, so each is encoded once.
        final Map<Component, ByteBuf> encoded = new IdentityHashMap<>(4);
        try {
            for (final Player recipient : recipients) {
                final RecipientViews.View view = views.of(recipient);
                final User user = PacketEvents.getAPI().getPlayerManager().getUser(recipient);
                if (user == null || user.getEncoderState() != ConnectionState.PLAY) {
                    // Not in the play state yet, such as during reconfiguration: the server queues it.
                    recipient.sendMessage(view.shown());
                } else {
                    final ByteBuf bytes = encoded.computeIfAbsent(view.shown(), PacketDelivery::encode);
                    // Each write gets its own view of the shared bytes; the pipeline releases it once sent.
                    protocol.sendPacketSilently(user.getChannel(), bytes.retainedDuplicate());
                }
                // Remembered whichever way it went: what the player was sent is what a redraw shows.
                views.sent(recipient, view);
            }
        } finally {
            for (final ByteBuf bytes : encoded.values()) {
                bytes.release();
            }
        }
    }

    @Override
    public void sendUnrecorded(@NotNull Player player, @NotNull Component message) {
        final User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        if (user == null || user.getEncoderState() != ConnectionState.PLAY) {
            player.sendMessage(message);
            return;
        }
        // Past PacketEvents' listeners, so the foreign chat recorder does not keep it as a line.
        PacketEvents.getAPI().getProtocolManager().sendPacketSilently(user.getChannel(), encode(message));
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
}
