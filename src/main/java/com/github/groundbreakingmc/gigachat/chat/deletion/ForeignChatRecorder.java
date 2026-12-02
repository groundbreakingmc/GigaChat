package com.github.groundbreakingmc.gigachat.chat.deletion;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.protocol.chat.ChatType;
import com.github.retrooper.packetevents.protocol.chat.message.ChatMessage_v1_19_3;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChatMessage;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDisguisedChat;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Remembers chat lines that other plugins and the server send, so a redraw after a deletion
 * keeps them. GigaChat's own lines are written past PacketEvents' listeners and recorded by the
 * delivery itself, so they are never seen twice.
 *
 * <p>System and disguised chat are kept as the packet bytes and sent again as they are; decoding
 * their NBT for every player would cost far more, and most lines are never redrawn. Signed player
 * chat is decoded, with the chat type's decoration applied, and redrawn as a plain line.
 *
 * <p>Only loaded when PacketEvents is installed.
 */
public final class ForeignChatRecorder extends PacketListenerAbstract {

    private final MessageDeletion deletion;
    private @Nullable PacketListenerCommon registered;

    /**
     * Creates the recorder. It records nothing until {@link #register()}.
     *
     * @param deletion where the lines go
     */
    public ForeignChatRecorder(@NotNull MessageDeletion deletion) {
        super(PacketListenerPriority.MONITOR);
        this.deletion = deletion;
    }

    /** Starts recording. */
    public void register() {
        if (this.registered == null) {
            this.registered = PacketEvents.getAPI().getEventManager().registerListener(this);
        }
    }

    /** Stops recording. */
    public void unregister() {
        if (this.registered != null) {
            PacketEvents.getAPI().getEventManager().unregisterListener(this.registered);
            this.registered = null;
        }
    }

    @Override
    public void onPacketSend(@NotNull PacketSendEvent event) {
        if (event.isCancelled()) return;
        final UUID playerId = event.getUser().getUUID();
        if (playerId == null) return;

        final PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Server.SYSTEM_CHAT_MESSAGE || type == PacketType.Play.Server.DISGUISED_CHAT) {
            // A listener before this one changed the packet through a wrapper: the buffer still holds
            // the old one, and the wrapper is what the player will see. PacketEvents also reports
            // re-encoding without any wrapper; then the buffer is final.
            if (event.needsReEncode() && event.getLastUsedWrapper() != null) {
                final Component line = this.fromWrapper(event);
                if (line != null) this.deletion.recordForeign(playerId, line);
                return;
            }
            final ByteBuf buffer = (ByteBuf) event.getByteBuf();
            // The system chat packet ends with its overlay flag: action bar text is not a chat line.
            if (type == PacketType.Play.Server.SYSTEM_CHAT_MESSAGE && buffer.getByte(buffer.writerIndex() - 1) != 0) return;
            // The whole packet, native id first, from the start whatever has been read of it.
            this.deletion.recordForeignPacket(playerId, ByteBufUtil.getBytes(buffer, 0, buffer.writerIndex()));
            return;
        }
        if (type == PacketType.Play.Server.CHAT_MESSAGE) {
            // Signed player chat cannot be sent again as it is: the client would reject the signature
            // chain. It is decoded and kept as a plain line; under GigaChat such packets are rare.
            final var packet = new WrapperPlayServerChatMessage(event);
            final Component line = packet.getMessage() instanceof ChatMessage_v1_19_3 message
                    ? decorate(message.getUnsignedChatContent().orElse(message.getChatContent()), message.getChatFormatting())
                    : packet.getMessage().getChatContent();
            this.deletion.recordForeign(playerId, line);
        }
    }

    /** Drops lines recorded before the player joined or after they left. */
    @Override
    public void onUserDisconnect(@NotNull UserDisconnectEvent event) {
        final UUID playerId = event.getUser().getUUID();
        if (playerId != null) this.deletion.forget(playerId);
    }

    private @Nullable Component fromWrapper(PacketSendEvent event) {
        final PacketWrapper<?> wrapper = event.getLastUsedWrapper();
        if (wrapper instanceof WrapperPlayServerSystemChatMessage system) {
            return system.isOverlay() ? null : system.getMessage();
        }
        if (wrapper instanceof WrapperPlayServerDisguisedChat disguised) {
            return decorate(disguised.getMessage(), disguised.getChatFormatting());
        }
        // Changed through a wrapper this recorder does not know: nothing reliable to keep.
        return null;
    }

    private static Component decorate(Component content, @Nullable ChatType.Bound formatting) {
        if (formatting == null) return content;
        return formatting.getType().getChatDecoration().decorate(content, formatting);
    }
}
