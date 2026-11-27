package com.github.groundbreakingmc.gigachat.chat.deletion;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

/**
 * One line of a player's chat as GigaChat remembers it: a component, or for a line of another
 * plugin the packet exactly as it was sent.
 *
 * <p>A line of another plugin is kept as bytes because most lines are never redrawn: copying the
 * packet costs far less than turning its NBT into a component for every player, and a redraw
 * simply sends the packet again.
 *
 * @param messageId the GigaChat message id, or {@link #FOREIGN} for a line GigaChat did not send
 * @param shown     the line as the player saw it, with the delete button if they got one; {@code null} for a packet
 * @param content   the line without the delete button, the same instance as {@code shown} when there
 *                  was none; {@code null} for a packet
 * @param packet    the packet as sent, native id first; {@code null} for a component
 */
record HistoryEntry(int messageId, @Nullable Component shown, @Nullable Component content, byte @Nullable [] packet) {

    /** The id of lines GigaChat did not send. */
    static final int FOREIGN = 0;

    static HistoryEntry component(int messageId, Component shown, Component content) {
        return new HistoryEntry(messageId, shown, content, null);
    }

    static HistoryEntry packet(byte[] packet) {
        return new HistoryEntry(FOREIGN, null, null, packet);
    }
}
