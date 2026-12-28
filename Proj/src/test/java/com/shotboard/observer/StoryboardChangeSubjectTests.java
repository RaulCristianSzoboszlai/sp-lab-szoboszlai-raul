package com.shotboard.observer;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests of the Observer pattern: who is notified, and with what.
 */
@Tag("unit")
class StoryboardChangeSubjectTests {

    private static final StoryboardChange CHANGE =
            new StoryboardChange(1L, StoryboardChange.SHOT, StoryboardChange.CREATED, 100L);

    private final StoryboardChangeSubject subject = new StoryboardChangeSubject();
    private final Observer first = mock(Observer.class);
    private final Observer second = mock(Observer.class);

    private void change() {
        subject.changed(1L, StoryboardChange.SHOT, StoryboardChange.CREATED, 100L);
    }

    @Test
    void aChangeIsRememberedAndSentToEveryObserverInOrder() {
        subject.attach(first);
        subject.attach(second);
        assertNull(subject.getLastChange());

        change();

        InOrder order = inOrder(first, second);
        order.verify(first).update(CHANGE);
        order.verify(second).update(CHANGE);
        assertEquals(CHANGE, subject.getLastChange());
    }

    @Test
    void aDetachedObserverIsNoLongerNotified() {
        subject.attach(first);
        subject.attach(second);
        subject.detach(first);
        assertEquals(1, subject.getObserversCount());

        change();

        verifyNoInteractions(first);
        verify(second).update(CHANGE);
    }

    @Test
    void anObserverMayDetachItselfDuringTheNotification() {
        // what happens when a browser is gone: the emitter fails and its callback detaches the observer
        doAnswer(call -> {
            subject.detach(first);
            return null;
        }).when(first).update(any());
        subject.attach(first);
        subject.attach(second);

        change();
        change();

        verify(first, times(1)).update(CHANGE);
        verify(second, times(2)).update(CHANGE);
    }

    @Test
    void aChangeWithoutObserversIsStillRemembered() {
        change();
        assertEquals(CHANGE, subject.getLastChange());
    }
}
