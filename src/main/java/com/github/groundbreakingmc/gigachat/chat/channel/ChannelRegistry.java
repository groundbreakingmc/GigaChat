package com.github.groundbreakingmc.gigachat.chat.channel;

import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The loaded channels. Immutable: a reload builds a new registry.
 */
public final class ChannelRegistry {

    private final List<Channel> channels;
    private final List<String> ids;
    private final Map<Character, Channel> bySymbol;
    private final @Nullable Channel defaultChannel;

    /**
     * Creates a registry and checks that symbols do not clash.
     *
     * @param channels the loaded channels
     * @throws IllegalArgumentException if two channels share a symbol or both are the default
     */
    public ChannelRegistry(@NotNull Collection<Channel> channels) {
        this.channels = List.copyOf(channels);
        this.ids = this.channels.stream().map(Channel::id).toList();
        final Map<Character, Channel> bySymbol = new HashMap<>();
        final Set<String> ids = new HashSet<>();
        for (final Channel channel : this.channels) {
            if (!ids.add(channel.id())) {
                throw new IllegalArgumentException("Two channel files are named '" + channel.id() + "' apart from letter case");
            }
        }
        Channel defaultChannel = null;
        for (final Channel channel : this.channels) {
            final Channel previous = channel.symbol() == Channel.NO_SYMBOL
                    ? defaultChannel
                    : bySymbol.get(channel.symbol());
            if (previous != null) {
                throw new IllegalArgumentException("Channels '" + previous.id() + "' and '" + channel.id()
                        + "' have the same symbol; only one channel may have each symbol, and only one may have none");
            }
            if (channel.symbol() == Channel.NO_SYMBOL) {
                defaultChannel = channel;
            } else {
                bySymbol.put(channel.symbol(), channel);
            }
        }
        this.bySymbol = Map.copyOf(bySymbol);
        this.defaultChannel = defaultChannel;
    }

    /**
     * Finds the channel a message goes to: by its first character, else the player's own channel,
     * else the default channel.
     *
     * @param text      the message as the player typed it, not empty
     * @param preferred the channel the player chose with {@code /channel}, or {@code null}
     * @return the channel and the text without its symbol, or {@code null} if the message has no
     * symbol and there is neither a chosen nor a default channel
     */
    public @Nullable Routed route(@NotNull String text, @Nullable Channel preferred) {
        final Channel bySymbol = this.bySymbol.get(text.charAt(0));
        if (bySymbol != null) {
            final String rest = text.substring(1).stripLeading();
            // A lone symbol is a message of its own, not an empty message to that channel.
            if (!rest.isEmpty()) return new Routed(bySymbol, rest);
        }
        if (preferred != null) return new Routed(preferred, text);
        return this.defaultChannel == null ? null : new Routed(this.defaultChannel, text);
    }

    /**
     * Releases what the checks of every channel keep for a player who left.
     *
     * @param playerId the player who left
     */
    public void forget(@NotNull UUID playerId) {
        for (final Channel channel : this.channels) {
            channel.checks().forget(playerId);
        }
    }

    /**
     * Returns the channel messages without a symbol go to, unless a player chose another.
     *
     * @return the channel without a symbol, or {@code null} if every channel has one
     */
    public @Nullable Channel defaultChannel() {
        return this.defaultChannel;
    }

    /**
     * Returns the channel a player's messages without a symbol go to.
     *
     * @param player the player
     * @param data   the player's data
     * @return the channel they chose while it exists and they may use it, otherwise the default
     * channel, or {@code null} if there is neither
     */
    public @Nullable Channel current(@NotNull Player player, @NotNull PlayerData data) {
        final String id = data.get(PlayerSetting.CHANNEL);
        final Channel chosen = id == null ? null : this.byId(id);
        return chosen != null && chosen.allows(player) ? chosen : this.defaultChannel;
    }

    /**
     * Finds a channel by id.
     *
     * @param id the channel id in any case
     * @return the channel, or {@code null} if none has this id
     */
    public @Nullable Channel byId(@NotNull String id) {
        for (final Channel channel : this.channels) {
            if (channel.id().equalsIgnoreCase(id)) return channel;
        }
        return null;
    }

    /**
     * Returns the ids of all channels, such as for completing a command.
     *
     * @return the ids in load order
     */
    public @NotNull List<String> ids() {
        return this.ids;
    }

    /**
     * Returns all channels.
     *
     * @return the channels in load order
     */
    public @NotNull List<Channel> channels() {
        return this.channels;
    }

    /**
     * A message matched to its channel.
     *
     * @param channel the channel
     * @param text    the message without the channel symbol
     */
    public record Routed(@NotNull Channel channel, @NotNull String text) {
    }
}
