package com.github.groundbreakingmc.gigachat.chat.delivery;

import com.github.groundbreakingmc.gigachat.chat.ChatLine;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Sends messages through the server's own Adventure API.
 *
 * <p>Each format the recipients chose is rendered once per message and the component is shared by
 * everyone who sees it; a viewer-dependent one is rendered per recipient. The server still encodes
 * the packet for every recipient.
 */
public final class AudienceDelivery implements MessageDelivery {

    private final FormatChoice formats;

    /**
     * Creates the delivery.
     *
     * @param formats which format each recipient sees messages in
     */
    public AudienceDelivery(@NotNull FormatChoice formats) {
        this.formats = formats;
    }

    @Override
    public void deliver(@NotNull ChatLine line, @NotNull List<Player> recipients, @Nullable MessageDeletion deletion) {
        final RecipientViews views = new RecipientViews(line, this.formats, deletion);
        for (final Player recipient : recipients) {
            final RecipientViews.View view = views.of(recipient);
            recipient.sendMessage(view.shown());
            views.sent(recipient, view);
        }
    }

    @Override
    public void sendUnrecorded(@NotNull Player player, @NotNull Component message) {
        player.sendMessage(message);
    }
}
