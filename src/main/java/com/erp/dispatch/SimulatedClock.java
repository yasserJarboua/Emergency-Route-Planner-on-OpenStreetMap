package com.erp.dispatch;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * A clock that only moves when told to.
 */
public final class SimulatedClock {
    private Instant now;

    public SimulatedClock(Instant start) {
        this.now = Objects.requireNonNull(start);
    }

    public Instant now() {
        return now;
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
        now = target;
    }
}
