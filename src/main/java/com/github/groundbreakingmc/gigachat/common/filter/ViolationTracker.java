package com.github.groundbreakingmc.gigachat.common.filter;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts each player's recent violations per filter. Thread-safe.
 *
 * <p>Lives as long as the plugin: a reload does not forgive violations, and neither does leaving
 * and joining again. A violation counts until it is older than the configured window.
 */
public final class ViolationTracker {

    private final Map<UUID, Map<String, Deque<Long>>> violations = new ConcurrentHashMap<>();

    /**
     * Records a violation.
     *
     * @param playerId     the player
     * @param filterId     the filter that found it
     * @param windowMillis how long a violation counts
     * @return the number of violations of this filter within the window, this one included
     */
    public int record(@NotNull UUID playerId, @NotNull String filterId, long windowMillis) {
        final long now = System.currentTimeMillis();
        final int[] count = new int[1];
        // One atomic step per player, so pruning cannot drop the deque while it is being added to.
        this.violations.compute(playerId, (id, byFilter) -> {
            final Map<String, Deque<Long>> filters = byFilter != null ? byFilter : new HashMap<>();
            final Deque<Long> times = filters.computeIfAbsent(filterId, key -> new ArrayDeque<>());
            prune(times, now - windowMillis);
            times.addLast(now);
            count[0] = times.size();
            return filters;
        });
        return count[0];
    }

    /**
     * Drops violations older than the window, and players left without any.
     *
     * @param windowMillis how long a violation counts
     */
    public void prune(long windowMillis) {
        final long oldest = System.currentTimeMillis() - windowMillis;
        for (final UUID playerId : this.violations.keySet()) {
            this.violations.computeIfPresent(playerId, (id, byFilter) -> {
                byFilter.values().removeIf(times -> {
                    prune(times, oldest);
                    return times.isEmpty();
                });
                return byFilter.isEmpty() ? null : byFilter;
            });
        }
    }

    private static void prune(Deque<Long> times, long oldest) {
        while (!times.isEmpty() && times.peekFirst() < oldest) times.pollFirst();
    }
}
