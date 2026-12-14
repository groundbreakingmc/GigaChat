package com.github.groundbreakingmc.gigachat.common.delivery;

import com.github.groundbreakingmc.mylib.config.Config;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Sends chat lines to players.
 *
 * <p>A message for many players goes through one {@link Batch}: every component instance sent in
 * it is turned into a packet once, however many players get it.
 */
public interface MessageDelivery {

    /**
     * Chooses how messages reach players: through PacketEvents when it is installed and
     * {@code use-packetevents} in {@code config.yml} is on, otherwise through the server's API.
     * With PacketEvents, {@code compress-once} chooses whether each packet is compressed once for
     * everyone.
     *
     * @param plugin the plugin, whose server tells whether PacketEvents is installed and how
     *               packets are compressed
     * @param config {@code config.yml}
     * @return a new delivery
     */
    static @NotNull MessageDelivery choose(@NotNull Plugin plugin, @NotNull Config config) {
        final boolean packetEvents = plugin.getServer().getPluginManager().isPluginEnabled("packetevents");
        // PacketDelivery is only touched here, so its PacketEvents classes load only when installed.
        return packetEvents && config.boolOr("use-packetevents", true)
                ? new PacketDelivery(plugin.getServer(), config.boolOr("compress-once", true))
                : new AudienceDelivery();
    }

    /**
     * Starts sending one message to many players. Close the batch when done.
     *
     * @return a new batch
     */
    @NotNull Batch batch();

    /**
     * Sends one component to one player.
     *
     * @param player  the recipient
     * @param message the component
     */
    default void send(@NotNull Player player, @NotNull Component message) {
        try (final Batch batch = this.batch()) {
            batch.send(player, message);
        }
    }

    /**
     * Sends a packet as it was recorded, such as another plugin's chat line in a redraw. Only the
     * packet delivery records packets, so only it is asked to send them.
     *
     * @param player the recipient
     * @param packet the packet, native id first
     */
    default void sendPacket(@NotNull Player player, byte @NotNull [] packet) {
        throw new UnsupportedOperationException("Only the packet delivery sends recorded packets");
    }

    /**
     * One message on its way to many players. Not thread-safe: one thread sends through it.
     */
    interface Batch extends AutoCloseable {

        /**
         * Sends a component to a player, at the latest when the batch is closed. The same
         * component instance sent again in this batch reuses its packet.
         *
         * @param player  the recipient
         * @param message the component
         */
        void send(@NotNull Player player, @NotNull Component message);

        /**
         * Writes the packets that are still waiting and frees them.
         */
        @Override
        void close();
    }
}
