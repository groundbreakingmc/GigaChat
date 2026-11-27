package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.chat.autoreply.AutoReplies;
import com.github.groundbreakingmc.gigachat.chat.channel.Channel;
import com.github.groundbreakingmc.gigachat.common.text.Template;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A chat message that passed its channel's checks, on this server or on the one it came from.
 *
 * @param id        the message's number on this server, short enough for a moderator to type
 * @param uuid      the message's id across the network, so a deletion reaches every server
 * @param sender    who wrote the message
 * @param channel   the channel the message goes to
 * @param text      the message text, without the channel symbol
 * @param body      the text with colors, links and mentions, or {@code null} when it is plain text
 * @param mentioned the players of this server mentioned in the message
 * @param reply     the auto-reply to send after the message, or {@code null}
 * @param renders   the message in the formats that do not depend on the viewer, rendered once
 */
public record ChatLine(int id, @NotNull UUID uuid, @NotNull ChatSender sender, @NotNull Channel channel, @NotNull String text,
                       @Nullable Component body, @NotNull List<Player> mentioned, AutoReplies.@Nullable Reply reply,
                       @NotNull SharedRenders renders) {

    /**
     * Creates a message with nothing rendered yet.
     *
     * @param id        the message's number on this server
     * @param uuid      the message's id across the network
     * @param sender    who wrote the message
     * @param channel   the channel the message goes to
     * @param text      the message text, without the channel symbol
     * @param body      the text with colors, links and mentions, or {@code null} when it is plain text
     * @param mentioned the players of this server mentioned in the message
     * @param reply     the auto-reply to send after the message, or {@code null}
     */
    public ChatLine(int id, @NotNull UUID uuid, @NotNull ChatSender sender, @NotNull Channel channel, @NotNull String text,
                    @Nullable Component body, @NotNull List<Player> mentioned, AutoReplies.@Nullable Reply reply) {
        this(id, uuid, sender, channel, text, body, mentioned, reply, new SharedRenders());
    }

    /**
     * Returns the message in a format that does not depend on the viewer, rendered once for
     * everyone who sees it in that format.
     *
     * @param format the format
     * @return the rendered message
     */
    public @NotNull Component render(@NotNull Template<ChatView> format) {
        return this.renders.of(format, this);
    }
}
