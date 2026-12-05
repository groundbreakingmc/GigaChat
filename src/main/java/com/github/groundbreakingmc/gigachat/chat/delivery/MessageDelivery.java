package com.github.groundbreakingmc.gigachat.chat.delivery;

import com.github.groundbreakingmc.gigachat.chat.ChatLine;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import com.github.groundbreakingmc.mylib.config.Config;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Sends formatted messages to their recipients.
 */
public interface MessageDelivery {

    /**
     * Chooses how messages reach players: through PacketEvents when it is installed and
     * {@code use-packetevents} in {@code config.yml} is on, otherwise through the server's API.
     *
     * @param plugin  the plugin, to see whether PacketEvents is installed
     * @param formats the format each player chose
     * @param config  {@code config.yml}
     * @return a new delivery
     */
    static @NotNull MessageDelivery choose(@NotNull Plugin plugin, @NotNull FormatChoice formats,
                                           @NotNull Config config) {
        final boolean packetEvents = plugin.getServer().getPluginManager().isPluginEnabled("packetevents");
        // PacketDelivery is only touched here, so its PacketEvents classes load only when installed.
        return packetEvents && config.boolOr("use-packetevents", true)
                ? new PacketDelivery(formats)
                : new AudienceDelivery(formats);
    }

    /**
     * Sends the message to every recipient in the format they chose, with the delete button for
     * moderators, and remembers what each recipient saw.
     *
     * @param line       the message that passed all checks
     * @param recipients the players who receive it
     * @param deletion   remembers chat for deletions, or {@code null} when deletion is off
     */
    void deliver(@NotNull ChatLine line, @NotNull List<Player> recipients, @Nullable MessageDeletion deletion);

    /**
     * Sends a component that must not be remembered as a chat line, such as a redrawn chat.
     *
     * @param player  the recipient
     * @param message the component
     */
    void sendUnrecorded(@NotNull Player player, @NotNull Component message);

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
}
