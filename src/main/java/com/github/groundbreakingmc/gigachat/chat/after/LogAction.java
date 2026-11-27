package com.github.groundbreakingmc.gigachat.chat.after;

import com.github.groundbreakingmc.gigachat.chat.ChatLine;
import com.github.groundbreakingmc.gigachat.common.log.MessageLog;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Writes each sent message to the message log, with the number of players who received it.
 */
public final class LogAction implements AfterSendAction {

    private final MessageLog log;

    /**
     * Creates the action.
     *
     * @param log where messages are written
     */
    public LogAction(@NotNull MessageLog log) {
        this.log = log;
    }

    @Override
    public void afterSend(@NotNull ChatLine line, @NotNull List<Player> recipients) {
        final String origin = line.sender().player() == null ? " (from another server)" : "";
        this.log.write(line.channel().id(), line.sender().name() + origin + ": " + line.text()
                + " (" + recipients.size() + " recipients)");
    }
}
