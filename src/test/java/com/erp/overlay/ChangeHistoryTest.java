package com.erp.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class ChangeHistoryTest {
    private final ChangeHistory history = new ChangeHistory();

    @Test
    void runningAChangeAppliesIt() {
        OverlayChange change = mock(OverlayChange.class);

        assertEquals(change, history.run(change));

        verify(change).apply();
        verify(change, never()).undo();
        assertTrue(history.canUndo());
    }

    @Test
    void changesAreUndoneLastFirst() {
        OverlayChange first = mock(OverlayChange.class);
        OverlayChange second = mock(OverlayChange.class);
        history.run(first);
        history.run(second);

        assertEquals(Optional.of(second), history.undo());
        assertEquals(Optional.of(first), history.undo());

        InOrder order = inOrder(first, second);
        order.verify(second).undo();
        order.verify(first).undo();
        assertFalse(history.canUndo());
    }

    @Test
    void thereIsNothingToUndoAtTheStart() {
        assertFalse(history.canUndo());
        assertEquals(Optional.empty(), history.undo());
    }
}
