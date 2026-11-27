package com.github.groundbreakingmc.gigachat.common.network;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * What servers of a network tell each other.
 */
public sealed interface NetworkMessage {

    /**
     * A message of a chat channel with {@code range: network}.
     *
     * @param uuid    the message's id across the network
     * @param channel the channel id; servers without a network channel of that id ignore it
     * @param sender  the author
     * @param text    the message after the checks of the author's server
     */
    record Chat(@NotNull UUID uuid, @NotNull String channel, @NotNull RemoteSender sender,
                @NotNull String text) implements NetworkMessage {
    }

    /**
     * A chat message or a broadcast deleted on one server, to be deleted everywhere.
     *
     * @param uuid      the message's id across the network
     * @param deletedBy who deleted it, shown to moderators
     */
    record Delete(@NotNull UUID uuid, @NotNull String deletedBy) implements NetworkMessage {
    }

    /**
     * A broadcast.
     *
     * @param uuid        the broadcast's id across the network
     * @param sender      the author, or {@code null} for a console or command block
     * @param consoleName the name of an author that is not a player; empty for a player
     * @param text        the message
     */
    record Broadcast(@NotNull UUID uuid, @Nullable RemoteSender sender, @NotNull Component consoleName,
                     @NotNull String text)
            implements NetworkMessage {
    }
}
