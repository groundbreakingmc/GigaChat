package com.github.groundbreakingmc.gigachat.chat.channel;

import com.github.groundbreakingmc.gigachat.chat.ChatLine;
import com.github.groundbreakingmc.gigachat.chat.ChatView;
import com.github.groundbreakingmc.gigachat.chat.after.AfterSendAction;
import com.github.groundbreakingmc.gigachat.common.check.CheckChain;
import com.github.groundbreakingmc.gigachat.common.format.FormatSelector;
import com.github.groundbreakingmc.gigachat.common.player.MessageStyles;
import com.github.groundbreakingmc.gigachat.common.text.Template;
import com.github.groundbreakingmc.gigachat.chat.recipient.RecipientSelector;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A chat channel, built from one file in {@code channels/}.
 *
 * @param id          the file name without {@code .yml}; used in permissions
 * @param displayName the name shown in messages, such as the {@code /channel} list
 * @param prefix      what formats show as {@code {channel}}
 * @param symbol      the character that sends a message to this channel, or {@link #NO_SYMBOL} for the default channel
 * @param formats     how messages look, in each format a player may choose
 * @param spyFormats  how messages look to players who spy on the channel
 * @param networkFormats how messages from other servers look
 * @param personalNetworkFormats {@code true} to show messages from other servers in each viewer's
 *                    format; otherwise everyone sees them in the {@code default} format, which
 *                    relies on nothing the sender's server may not have sent
 * @param permission  needed both to write to and to read the channel, or {@code null} for an open channel
 * @param recipients  who receives a message on this server
 * @param network     {@code true} if messages also go to every server of the network
 * @param checks      what a message must pass, in order
 * @param afterSend   what happens once a message is sent
 * @param groupStyles the group styles for {@code {color}} in this channel, or {@code null} for those of preferences.yml
 */
public record Channel(@NotNull String id,
                      @NotNull Component displayName,
                      @NotNull Component prefix,
                      char symbol,
                      @NotNull FormatSelector<ChatView> formats,
                      @NotNull FormatSelector<ChatView> spyFormats,
                      @NotNull FormatSelector<ChatView> networkFormats,
                      boolean personalNetworkFormats,
                      @Nullable String permission,
                      @NotNull RecipientSelector recipients,
                      boolean network,
                      @NotNull CheckChain checks,
                      @NotNull List<AfterSendAction> afterSend,
                      @Nullable List<MessageStyles.GroupStyle> groupStyles) {

    /** The symbol of the default channel, which takes messages without a symbol. */
    public static final char NO_SYMBOL = '\0';

    /**
     * Creates a channel.
     */
    public Channel {
        afterSend = List.copyOf(afterSend);
    }

    /**
     * Returns the template a viewer sees a message in.
     *
     * @param line         the message
     * @param viewerFormat the format the viewer chose, or {@code null} for the default
     * @param spy          {@code true} for a spy's copy
     * @return the template
     */
    public @NotNull Template<ChatView> template(@NotNull ChatLine line, @Nullable String viewerFormat, boolean spy) {
        if (line.sender().player() != null) return (spy ? this.spyFormats : this.formats).get(viewerFormat);
        // From another server: one shared look unless the owner allowed personal formats for it.
        final String format = this.personalNetworkFormats ? viewerFormat : null;
        return (spy ? this.spyFormats : this.networkFormats).get(format);
    }

    /**
     * Returns every {@code sender:} key this channel's templates use, for a message sent to other servers.
     *
     * @return the keys of the chat, spy and network templates of every format
     */
    public @NotNull Set<String> senderKeys() {
        final Set<String> keys = new HashSet<>(this.formats.senderKeys());
        keys.addAll(this.spyFormats.senderKeys());
        keys.addAll(this.networkFormats.senderKeys());
        return keys;
    }

    /**
     * Tells whether a format or spy format of a message written here depends on the viewer.
     *
     * @return {@code true} if such messages are rendered once per viewer
     */
    public boolean viewerDependent() {
        return this.formats.viewerDependent() || this.spyFormats.viewerDependent();
    }

    /**
     * Tells whether a player may write to and read the channel.
     *
     * @param player the player
     * @return {@code true} for an open channel or with its permission
     */
    public boolean allows(@NotNull Player player) {
        return this.permission == null || player.hasPermission(this.permission);
    }
}
