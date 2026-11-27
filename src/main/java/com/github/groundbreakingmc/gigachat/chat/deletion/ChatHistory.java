package com.github.groundbreakingmc.gigachat.chat.deletion;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * The last lines of one player's chat. Thread-safe: lines arrive from chat threads and, for
 * messages of other plugins, from network threads.
 *
 * <p>The client keeps at most 100 messages, so remembering more would never be shown again.
 */
final class ChatHistory {

    static final int CAPACITY = 100;

    private final Deque<HistoryEntry> entries = new ArrayDeque<>(CAPACITY);

    synchronized void add(@NotNull HistoryEntry entry) {
        if (this.entries.size() == CAPACITY) this.entries.removeFirst();
        this.entries.addLast(entry);
    }

    /**
     * Removes or replaces the lines of a message.
     *
     * @param messageId the message
     * @param replace   gives the line to keep in place of a deleted one, or {@code null} to drop it
     * @return the lines after the change, or {@code null} if this player never saw the message
     */
    synchronized List<HistoryEntry> delete(int messageId, UnaryOperator<HistoryEntry> replace) {
        boolean found = false;
        final List<HistoryEntry> kept = new ArrayList<>(this.entries.size());
        for (final HistoryEntry entry : this.entries) {
            if (entry.messageId() != messageId) {
                kept.add(entry);
                continue;
            }
            found = true;
            final HistoryEntry replacement = replace.apply(entry);
            if (replacement != null) kept.add(replacement);
        }
        if (!found) return null;
        this.entries.clear();
        this.entries.addAll(kept);
        return kept;
    }
}
