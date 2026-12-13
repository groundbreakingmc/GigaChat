package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.chat.after.AfterSendAction;
import com.github.groundbreakingmc.gigachat.chat.autoreply.AutoReplies;
import com.github.groundbreakingmc.gigachat.chat.channel.Channel;
import com.github.groundbreakingmc.gigachat.chat.channel.ChannelRegistry;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.chat.mention.Mentions;
import com.github.groundbreakingmc.gigachat.chat.spy.SpyNotifier;
import com.github.groundbreakingmc.gigachat.common.check.ChatLock;
import com.github.groundbreakingmc.gigachat.common.delivery.MessageDelivery;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import com.github.groundbreakingmc.gigachat.common.network.NetworkMessage;
import com.github.groundbreakingmc.gigachat.common.network.NetworkService;
import com.github.groundbreakingmc.gigachat.common.network.RemoteSender;
import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.MessageStyles;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import com.github.groundbreakingmc.gigachat.common.text.MessageBody;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Takes a message through its channel: checks, recipients, delivery, after-send actions, and for
 * network channels the other servers.
 *
 * <p>Split in two steps so that other plugins can still stop a message after it passed the
 * checks: {@link #prepare} runs with the chat listener, {@link #send} once the event is final.
 */
public final class ChatProcessor {

    private final PlayerDataStore players;
    private final MessageStyles styles;
    private final NetworkService network;
    private final SpyNotifier spies;
    private final ChatLock lock;
    private final MessageDeletion deletion;
    private final FormatChoice formats;

    /**
     * Creates a processor.
     *
     * @param players the shared player data, for ignore lists
     * @param styles  the style of each sender's messages, for {color}
     * @param network the other servers, for network channels
     * @param spies   shows messages to players who spy on their channel
     * @param lock     closes the chat for everyone without the bypass permission
     * @param deletion numbers the messages, whether deletion is on or not
     * @param formats  which format each recipient sees messages in
     */
    public ChatProcessor(@NotNull PlayerDataStore players, @NotNull MessageStyles styles, @NotNull NetworkService network, @NotNull SpyNotifier spies,
                         @NotNull ChatLock lock, @NotNull MessageDeletion deletion, @NotNull FormatChoice formats) {
        this.formats = formats;
        this.lock = lock;
        this.deletion = deletion;
        this.players = players;
        this.styles = styles;
        this.network = network;
        this.spies = spies;
    }

    /**
     * Routes a message to its channel and runs the channel's checks. Notices from the checks are
     * shown to the sender right away.
     *
     * @param settings the current settings
     * @param sender   the player who wrote the message
     * @param text     the message as typed
     * @return the message ready to send, or {@code null} if a check stopped it or no channel takes it
     */
    public @Nullable ChatLine prepare(@NotNull ChatSettings settings, @NotNull Player sender, @NotNull String text) {
        if (text.isBlank()) return null;

        final ChannelRegistry.Routed routed = settings.channels().route(text, this.preferredChannel(settings, sender));
        if (routed == null) return null;
        if (!routed.channel().allows(sender)) {
            sender.sendMessage(settings.noChannelAccess().render(routed.channel().displayName()));
            return null;
        }

        final Component locked = this.lock.reason(sender);
        if (locked != null) {
            sender.sendMessage(locked);
            return null;
        }
        final String checked = routed.channel().checks().run(sender, routed.text());
        if (checked == null) return null;
        if (MessageBody.isEmpty(checked, MessageBody.colorsOf(sender))) {
            sender.sendMessage(settings.emptyMessage());
            return null;
        }

        final AutoReplies.Reply reply = settings.autoReplies().match(sender, checked);
        if (reply != null && reply.hideMessage()) {
            // A question only the auto-reply answers: the author gets the answer, nobody sees the question.
            sender.sendMessage(reply.message());
            return null;
        }
        return this.line(settings, UUID.randomUUID(), ChatSender.local(sender, this.styles.of(sender, routed.channel().groupStyles())),
                routed.channel(), checked, reply);
    }

    /**
     * Sends a prepared message to its recipients, runs the channel's after-send actions and, for a
     * network channel, passes it to the other servers.
     *
     * @param line     the message returned by {@link #prepare}
     * @param settings the settings it was prepared with
     * @param deletion remembers chat for deletions, or {@code null} when deletion is off
     */
    public void send(@NotNull ChatLine line, @NotNull ChatSettings settings, @Nullable MessageDeletion deletion) {
        final Player sender = line.sender().player();
        this.deliver(line, line.channel().recipients().select(sender), settings, deletion);

        if (line.channel().network() && this.network.enabled()) {
            // Values of every format: each viewer there sees the message in the format they chose.
            final Map<String, Component> taken = line.renders().senderValues();
            final RemoteSender remote = new RemoteSender(sender.getUniqueId(), sender.getName(), taken != null ? taken
                    : settings.placeholders().snapshot(line.channel().senderKeys(), new ChatView(line, null)),
                    MessageBody.allowedCodes(sender), MessageBody.mayLink(sender), line.sender().style());
            this.network.publish(new NetworkMessage.Chat(line.uuid(), line.channel().id(), remote, line.text()));
        }
    }

    /**
     * Delivers a message from another server to everyone here, if this server has a network
     * channel of the same id. The checks ran on the sender's server.
     *
     * @param message  the message
     * @param settings the current settings
     * @param deletion remembers chat for deletions, or {@code null} when deletion is off
     */
    public void receive(@NotNull NetworkMessage.Chat message, @NotNull ChatSettings settings,
                        @Nullable MessageDeletion deletion) {
        final Channel channel = settings.channels().byId(message.channel());
        if (channel == null || !channel.network()) return;
        final ChatLine line = this.line(settings, message.uuid(), ChatSender.remote(message.sender()), channel,
                message.text(), null);
        this.deliver(line, List.copyOf(Bukkit.getOnlinePlayers()), settings, deletion);
    }

    /** The channel the player chose, while it exists and they may use it. */
    private @Nullable Channel preferredChannel(ChatSettings settings, Player sender) {
        final String id = this.players.get(sender).get(PlayerSetting.CHANNEL);
        if (id == null) return null;
        final Channel channel = settings.channels().byId(id);
        return channel != null && channel.allows(sender) ? channel : null;
    }

    private ChatLine line(ChatSettings settings, UUID uuid, ChatSender sender, Channel channel, String text,
                          AutoReplies.@Nullable Reply reply) {
        final Mentions.Found mentions = settings.mentions() == null
                ? Mentions.Found.NONE
                : settings.mentions().find(sender.player(), text);
        final var body = settings.body().render(text, sender.colors(), sender.mayLink(), mentions.spans());
        final ChatLine line = new ChatLine(this.deletion.nextId(), uuid, sender, channel, text, body,
                mentions.mentioned(), reply);
        // Formats rendered per viewer share the sender's values, taken once for the message.
        if (sender.player() != null && channel.viewerDependent()) {
            line.renders().senderValues(settings.placeholders().snapshot(channel.senderKeys(), new ChatView(line, null)));
        }
        return line;
    }

    private void deliver(ChatLine line, List<Player> selected, ChatSettings settings, @Nullable MessageDeletion deletion) {
        final List<Player> recipients = this.hearing(line, selected);
        if (deletion != null) deletion.remember(line.id(), line.uuid());
        try (final MessageDelivery.Batch batch = settings.delivery().batch()) {
            final RecipientViews views = new RecipientViews(line, this.formats, deletion);
            for (final Player recipient : recipients) {
                final RecipientViews.View view = views.of(recipient);
                batch.send(recipient, view.shown());
                views.sent(recipient, view);
            }
            this.spies.notify(line, recipients, batch, deletion);
        }
        for (final AfterSendAction action : line.channel().afterSend()) {
            action.afterSend(line, recipients);
        }
        if (line.reply() != null) {
            if (!line.reply().toEveryone()) {
                line.sender().player().sendMessage(line.reply().message());
            } else {
                for (final Player recipient : recipients) recipient.sendMessage(line.reply().message());
            }
        }
    }

    /** Drops recipients who may not read the channel, hid the chat, or ignore the sender in chat. */
    private List<Player> hearing(ChatLine line, List<Player> recipients) {
        final UUID senderId = line.sender().id();
        final List<Player> hearing = new ArrayList<>(recipients.size());
        for (final Player recipient : recipients) {
            if (!line.channel().allows(recipient)) continue;
            final PlayerData data = this.players.get(recipient);
            // A player who hid the chat still sees what they write themselves.
            if (data.has(PlayerFlag.HIDE_CHAT) && recipient != line.sender().player()) continue;
            if (!data.chatIgnores().contains(senderId)) hearing.add(recipient);
        }
        return hearing;
    }
}
