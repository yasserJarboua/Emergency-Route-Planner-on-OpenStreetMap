package com.erp.overlay;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

public final class ChangeHistory {
    private final Deque<OverlayChange> done = new ArrayDeque<>();

    public OverlayChange run(OverlayChange change) {
        change.apply();
        done.push(change);
        return change;
    }

    public Optional<OverlayChange> undo() {
        OverlayChange last = done.poll();
        if (last == null) {
            return Optional.empty();
        }
        last.undo();
        return Optional.of(last);
    }

    public boolean canUndo() {
        return !done.isEmpty();
    }
}
