package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.common.network.RemoteSender;
import com.github.groundbreakingmc.gigachat.common.text.MessageBody;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Who wrote a chat message: a player on this server, or one on another server of the network.
 *
 * @param id     the player's id
 * @param name   the player's name
 * @param player the player, when on this server
 * @param remote what the other server sent about the player, when not on this server
 * @param style  the player's message style for {@code {color}}, empty for none
 */
public record ChatSender(@NotNull UUID id, @NotNull String name, @Nullable Player player, @Nullable RemoteSender remote,
                         @NotNull String style) {

    /**
     * A player on this server.
     *
     * @param player the player
     * @param style  the player's message style, empty for none
     * @return the sender
     */
    public static @NotNull ChatSender local(@NotNull Player player, @NotNull String style) {
        return new ChatSender(player.getUniqueId(), player.getName(), player, null, style);
    }

    /**
     * A player on another server.
     *
     * @param remote what that server sent
     * @return the sender
     */
    public static @NotNull ChatSender remote(@NotNull RemoteSender remote) {
        return new ChatSender(remote.id(), remote.name(), null, remote, remote.style());
    }

    /**
     * Returns which color codes the sender may use in the message.
     *
     * @return the sender's color access
     */
    public @NotNull MessageBody.ColorAccess colors() {
        if (this.player != null) return MessageBody.colorsOf(this.player);
        return MessageBody.ColorAccess.of(this.remote.colors());
    }

    /**
     * Tells whether the sender may post clickable links.
     *
     * @return {@code true} if links in the message are clickable
     */
    public boolean mayLink() {
        return this.player != null ? MessageBody.mayLink(this.player) : this.remote.links();
    }
}
