package com.erp.dispatch;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * A clock that only moves when told to. Actions can be scheduled at a future instant; they run,
 * in time order, while the clock is advanced past them, and see {@link #now()} equal to their time.
 */
public final class SimulatedClock {
    private record Scheduled(Instant at, long order, Runnable action) {}

    private final PriorityQueue<Scheduled> pending = new PriorityQueue<>(
            Comparator.comparing(Scheduled::at).thenComparingLong(Scheduled::order));
    private Instant now;
    private long nextOrder;

    public SimulatedClock(Instant start) {
        this.now = Objects.requireNonNull(start);
    }

    public Instant now() {
        return now;
    }

    public void schedule(Instant at, Runnable action) {
        Objects.requireNonNull(action);
        if (at.isBefore(now)) {
            throw new IllegalArgumentException("Cannot schedule in the past: " + at + " < " + now);
        }
        pending.add(new Scheduled(at, nextOrder++, action));
    }

    public void advance(Duration duration) {
        if (duration.isNegative()) {
            throw new IllegalArgumentException("Time cannot go backwards: " + duration);
        }
        advanceTo(now.plus(duration));
    }

    public void advanceTo(Instant target) {
        if (target.isBefore(now)) {
            throw new IllegalArgumentException("Time cannot go backwards: " + target + " < " + now);
        }
        while (!pending.isEmpty() && !pending.peek().at().isAfter(target)) {
            Scheduled next = pending.remove();
            now = next.at();
            next.action().run();
        }
        now = target;
    }
}
