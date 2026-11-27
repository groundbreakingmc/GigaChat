package com.github.groundbreakingmc.gigachat.common.schedule;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnnouncementTimesTest {

    private static final long GAP = 30_000;

    @Test
    void farFromAnnouncementsNothingWaits() {
        final AnnouncementTimes times = new AnnouncementTimes();
        assertEquals(0, times.waitFor(1_000_000, GAP));
        times.sent(1_000_000);
        times.planned(1_300_000);
        assertEquals(0, times.waitFor(1_100_000, GAP));
    }

    @Test
    void rightAfterAnAnnouncementTheMessageWaitsForTheGap() {
        final AnnouncementTimes times = new AnnouncementTimes();
        times.sent(1_000_000);
        assertEquals(20_000, times.waitFor(1_010_000, GAP));
    }

    @Test
    void rightBeforeThePlannedAnnouncementTheMessageGoesAfterIt() {
        final AnnouncementTimes times = new AnnouncementTimes();
        times.planned(1_300_000);
        // Both timers fire at once, as they do when one interval is a multiple of the other.
        assertEquals(30_000, times.waitFor(1_300_000, GAP));
        assertEquals(40_000, times.waitFor(1_290_000, GAP));
    }
}
