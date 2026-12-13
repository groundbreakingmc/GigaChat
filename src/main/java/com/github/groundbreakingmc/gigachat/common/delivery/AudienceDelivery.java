package com.github.groundbreakingmc.gigachat.common.delivery;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Sends messages through the server's own Adventure API. The server encodes the packet for every
 * recipient.
 */
public final class AudienceDelivery implements MessageDelivery {

    private static final Batch BATCH = new Batch() {
        @Override
        public void send(@NotNull Player player, @NotNull Component message) {
            player.sendMessage(message);
        }

        @Override
        public void close() {
        }
    };

    @Override
    public @NotNull Batch batch() {
        return BATCH;
    }
}
