package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.chat.autoreply.AutoReplies;
import com.github.groundbreakingmc.gigachat.chat.channel.ChannelCommand;
import com.github.groundbreakingmc.gigachat.chat.clear.ClearCommand;
import com.github.groundbreakingmc.gigachat.chat.spy.SpyCommand;
import com.github.groundbreakingmc.gigachat.common.check.ChatLock;
import com.github.groundbreakingmc.gigachat.common.command.FlagToggleCommand;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.chat.channel.ChannelRegistry;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.chat.delivery.MessageDelivery;
import com.github.groundbreakingmc.gigachat.chat.mention.Mentions;
import com.github.groundbreakingmc.gigachat.common.text.MessageBody;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.event.EventPriority;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Everything the chat module loaded. Immutable: a reload builds new settings and swaps them in
 * one step, so a message is always handled with one consistent set.
 *
 * @param listenerPriority the priority at which chat messages are checked
 * @param channels         the loaded channels
 * @param delivery         how formatted messages reach players
 * @param mentions         finds {@code @name} mentions, or {@code null} when they are off
 * @param mentionSound     the server's sound for a mention, or {@code null} for none or when mentions are off
 * @param placeholders     the placeholders of chat formats, for values sent to other servers
 * @param body             turns the message text into {@code {message}}
 * @param deletion         how deletion looks, or {@code null} when deletion is off
 * @param deleteCommand    the delete command name followed by its aliases
 * @param deleteMessages   replies of the delete command
 * @param noChannelAccess  shown when a player writes to a channel they may not use; its context is the channel's name
 * @param autoReplies      answers to messages that match {@code autoreplies.yml}
 * @param emptyMessage     shown when a message would show nothing, such as a color code alone
 * @param spyMessages      replies of {@code /chatspy}
 * @param clearMessages    replies of {@code /clearchat}
 * @param channelMessages  replies of {@code /channel}
 * @param lockMessages     what {@code /chatlock} says
 * @param toggleMessages   replies of {@code /chattoggle}
 * @param mentionToggleMessages replies of {@code /mentiontoggle}
 * @param common           the messages several modules share
 */
public record ChatSettings(@NotNull EventPriority listenerPriority, @NotNull ChannelRegistry channels,
                           @NotNull MessageDelivery delivery, @Nullable Mentions mentions,
                           @Nullable Sound mentionSound,
                           @NotNull Placeholders<ChatView> placeholders, @NotNull MessageBody body,
                           MessageDeletion.@Nullable Settings deletion, @NotNull List<String> deleteCommand,
                           @NotNull DeleteMessages deleteMessages, @NotNull Text<Component> noChannelAccess,
                           @NotNull AutoReplies autoReplies, @NotNull Component emptyMessage,
                           SpyCommand.@NotNull Messages spyMessages, ClearCommand.@NotNull Messages clearMessages,
                           ChannelCommand.@NotNull Messages channelMessages, ChatLock.@NotNull Messages lockMessages,
                           FlagToggleCommand.@NotNull Messages toggleMessages,
                           FlagToggleCommand.@NotNull Messages mentionToggleMessages, @NotNull CommonMessages common) {

    /**
     * Replies of the delete command.
     *
     * @param usage    its context is the command as typed
     * @param deleted  its context is the number of players whose chat was redrawn
     * @param notFound shown when nobody online saw the message
     * @param disabled shown when deletion is off
     */
    public record DeleteMessages(@NotNull Text<String> usage, @NotNull Text<Long> deleted,
                                 @NotNull Component notFound, @NotNull Component disabled) {
    }
}
