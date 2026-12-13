package com.github.groundbreakingmc.gigachat.chat.spy;

import com.github.groundbreakingmc.gigachat.chat.ChatLine;
import com.github.groundbreakingmc.gigachat.chat.ChatView;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.common.delivery.MessageDelivery;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.text.Template;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Shows a channel's messages to players who spy on it and did not receive them, such as staff
 * far away from a local chat, or players they ignore. Each spy sees the {@code chat-spy} message
 * of the format they chose. A spy who hid the chat gets nothing.
 */
public final class SpyNotifier {

    /** Needed to spy on any channel, checked again at every message. */
    public static final String PERMISSION = "gigachat.command.chatspy";

    private final PlayerDataStore players;
    private final FormatChoice formats;

    /**
     * Creates the notifier.
     *
     * @param players where each player's spied channels are kept
     * @param formats which format each spy sees messages in
     */
    public SpyNotifier(@NotNull PlayerDataStore players, @NotNull FormatChoice formats) {
        this.players = players;
        this.formats = formats;
    }

    /**
     * Sends a message to its channel's spies.
     *
     * @param line       the message
     * @param recipients who already received it
     * @param batch      the batch the message goes to its recipients in, so spies share its packets
     * @param deletion   remembers what each spy saw, so a deletion reaches them too; or {@code null}
     */
    public void notify(@NotNull ChatLine line, @NotNull List<Player> recipients, @NotNull MessageDelivery.Batch batch,
                       @Nullable MessageDeletion deletion) {
        Set<Player> received = null;
        for (final Player spy : Bukkit.getOnlinePlayers()) {
            final PlayerData data = this.players.get(spy);
            if (spy == line.sender().player() || !data.spies(line.channel().id())) continue;
            // Hiding the chat hides spied chat too; spying still ignores the ignore list.
            if (data.has(PlayerFlag.HIDE_CHAT)) continue;
            if (!spy.hasPermission(PERMISSION)) continue;
            if (received == null) received = new HashSet<>(recipients);
            if (received.contains(spy)) continue;

            final Template<ChatView> format = line.channel().template(line, this.formats.of(spy), true);
            final Component message = format.viewerDependent()
                    ? format.text().render(new ChatView(line, spy))
                    : line.render(format);
            batch.send(spy, message);
            if (deletion != null) deletion.record(spy, line.id(), message, message);
        }
    }
}
