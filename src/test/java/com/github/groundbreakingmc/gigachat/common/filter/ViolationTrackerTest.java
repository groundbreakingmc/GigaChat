package com.github.groundbreakingmc.gigachat.common.filter;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ViolationTrackerTest {

    @Test
    void countsPerFilterWithinTheWindow() {
        final ViolationTracker tracker = new ViolationTracker();
        final UUID player = UUID.randomUUID();
        assertEquals(1, tracker.record(player, "caps", 60_000));
        assertEquals(2, tracker.record(player, "caps", 60_000));
        assertEquals(1, tracker.record(player, "spam", 60_000));
    }

    @Test
    void forgetsViolationsOlderThanTheWindow() throws InterruptedException {
        final ViolationTracker tracker = new ViolationTracker();
        final UUID player = UUID.randomUUID();
        tracker.record(player, "caps", 10);
        Thread.sleep(30);
        assertEquals(1, tracker.record(player, "caps", 10));
        Thread.sleep(30);
        tracker.prune(10);
        assertEquals(1, tracker.record(player, "caps", 60_000));
    }
}
