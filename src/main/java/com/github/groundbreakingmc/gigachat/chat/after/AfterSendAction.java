package com.github.groundbreakingmc.gigachat.chat.after;

import com.github.groundbreakingmc.gigachat.chat.ChatLine;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Reacts to a message that was already sent: tells the sender nobody heard it, plays a sound
 * to mentioned players, writes a log.
 */
public interface AfterSendAction {

    /**
     * Runs after the message reached its recipients.
     *
     * @param line       the message as it was sent
     * @param recipients the players who received it, the sender included
     */
    void afterSend(@NotNull ChatLine line, @NotNull List<Player> recipients);
}
