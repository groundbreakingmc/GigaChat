package com.github.groundbreakingmc.gigachat.common.schedule;

/**
 * When announcements and broadcasts reach the chat, so that other automatic messages, such as
 * chat game questions, keep apart from them instead of following them right away. Times are epoch
 * milliseconds. Thread-safe.
 */
public final class AnnouncementTimes {

    /** The last announcement or broadcast; 0 before the first one. */
    private volatile long last;
    /** The next planned announcement; 0 while none is planned. */
    private volatile long next;

    /**
     * Notes that an announcement or a broadcast was just sent.
     *
     * @param now the current time
     */
    public void sent(long now) {
        this.last = now;
    }

    /**
     * Notes when the next announcement is planned.
     *
     * @param time its time, or 0 when none is planned
     */
    public void planned(long time) {
        this.next = time;
    }

    /**
     * Returns when the next announcement is planned.
     *
     * @return its time, or 0 when none is planned
     */
    public long next() {
        return this.next;
    }

    /**
     * Tells how long a message must wait to be at least {@code gap} away from the last
     * announcement and from the next planned one. A message that would come too close before the
     * next announcement waits until after it.
     *
     * @param now the current time
     * @param gap the shortest time between the message and an announcement
     * @return the milliseconds to wait; 0 to send it now
     */
    public long waitFor(long now, long gap) {
        long start = Math.max(now, this.last + gap);
        final long next = this.next;
        if (next > 0 && start > next - gap && start < next + gap) start = next + gap;
        return start - now;
    }
}
