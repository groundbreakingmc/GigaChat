package com.github.groundbreakingmc.gigachat.common.filter.impl;

import com.github.groundbreakingmc.gigachat.common.check.CheckMemory;
import com.github.groundbreakingmc.gigachat.common.filter.Filter;
import com.github.groundbreakingmc.gigachat.common.filter.Verdict;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Finds a message that is nearly the same as several of the sender's recent messages.
 *
 * <p>Messages are compared by edit distance after lowercasing and collapsing spaces, so adding a
 * letter or changing case does not get around it. A message counts as recent for a limited time;
 * the recent messages outlive a rejoin and, with a shared {@link CheckMemory}, a reload.
 */
public final class SpamFilter implements Filter {

    private final int history;
    private final double minSimilarity;
    private final int maxSimilar;
    private final long forgetAfterMillis;
    private final LongSupplier clock;
    private final Map<UUID, Deque<Sent>> recent;

    /**
     * Creates the filter with a memory of its own.
     *
     * @param history           how many recent messages of each player are compared
     * @param similarityPercent from what similarity, in percent, two messages count as the same
     * @param maxSimilar        how many similar recent messages are allowed; one more is blocked
     * @param forgetAfterMillis how long a message counts as recent
     */
    public SpamFilter(int history, int similarityPercent, int maxSimilar, long forgetAfterMillis) {
        this(history, similarityPercent, maxSimilar, forgetAfterMillis, new CheckMemory(), System::currentTimeMillis);
    }

    /**
     * Creates the filter.
     *
     * @param history           how many recent messages of each player are compared
     * @param similarityPercent from what similarity, in percent, two messages count as the same
     * @param maxSimilar        how many similar recent messages are allowed; one more is blocked
     * @param forgetAfterMillis how long a message counts as recent
     * @param memory            where each player's recent messages are kept
     * @param clock             the current time in milliseconds
     */
    public SpamFilter(int history, int similarityPercent, int maxSimilar, long forgetAfterMillis,
                      @NotNull CheckMemory memory, @NotNull LongSupplier clock) {
        this.history = history;
        this.minSimilarity = similarityPercent / 100.0;
        this.maxSimilar = maxSimilar;
        this.forgetAfterMillis = forgetAfterMillis;
        this.clock = clock;
        this.recent = memory.of("spam", ConcurrentHashMap::new);
    }

    @Override
    public @NotNull Verdict check(@NotNull Player sender, @NotNull String text) {
        final String normalized = normalize(text);
        final long now = this.clock.getAsLong();
        final Deque<Sent> messages = this.recent.computeIfAbsent(sender.getUniqueId(), id -> new ArrayDeque<>());
        synchronized (messages) {
            while (!messages.isEmpty() && this.expired(messages.peekFirst(), now)) messages.removeFirst();
            while (messages.size() > this.history) messages.removeFirst();
            // Two rows for the edit distance, sized once for every comparison of this message.
            int longest = 0;
            for (final Sent previous : messages) longest = Math.max(longest, previous.text().length());
            final int[] rowA = new int[longest + 1];
            final int[] rowB = new int[longest + 1];
            int similar = 0;
            for (final Sent previous : messages) {
                if (similarity(normalized, previous.text(), rowA, rowB) >= this.minSimilarity) similar++;
            }
            if (similar >= this.maxSimilar) return new Verdict.Block();

            messages.addLast(new Sent(normalized, now));
            if (messages.size() > this.history) messages.removeFirst();
            return Verdict.PASS;
        }
    }

    /** Drops the players whose recent messages are all too old, of every player. */
    @Override
    public void forget(@NotNull UUID playerId) {
        final long now = this.clock.getAsLong();
        this.recent.values().removeIf(messages -> {
            synchronized (messages) {
                return messages.isEmpty() || this.expired(messages.peekLast(), now);
            }
        });
    }

    private boolean expired(Sent message, long now) {
        return message.time() + this.forgetAfterMillis <= now;
    }

    private static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    /** 1 for equal strings, 0 for completely different ones. */
    private static double similarity(String a, String b, int[] rowA, int[] rowB) {
        if (a.equals(b)) return 1.0;
        final int longest = Math.max(a.length(), b.length());
        return longest == 0 ? 1.0 : 1.0 - (double) distance(a, b, rowA, rowB) / longest;
    }

    /** Levenshtein distance with two rows of at least {@code b.length() + 1}, reused between calls. */
    private static int distance(String a, String b, int[] rowA, int[] rowB) {
        int[] previous = rowA;
        int[] current = rowB;
        for (int j = 0; j <= b.length(); j++) previous[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                final int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            final int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()];
    }

    /** A recent message, normalized, and when it was sent. */
    private record Sent(String text, long time) {
    }
}
