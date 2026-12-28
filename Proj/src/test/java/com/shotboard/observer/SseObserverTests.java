package com.shotboard.observer;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests of the observer that sends the changes to a browser, with a mock emitter.
 */
@Tag("unit")
class SseObserverTests {

    private static final StoryboardChange CHANGE =
            new StoryboardChange(1L, StoryboardChange.MOVIE, StoryboardChange.UPDATED, 1L);

    private final SseEmitter emitter = mock(SseEmitter.class);
    private final SseObserver observer = new SseObserver(emitter);

    @Test
    void theChangeIsSentAsJson() throws IOException {
        observer.update(CHANGE);
        verify(emitter).send(CHANGE, MediaType.APPLICATION_JSON);
        verify(emitter, never()).completeWithError(any());
    }

    @Test
    void aClosedBrowserEndsTheStreamWithoutFailingTheRequestThatMadeTheChange() throws IOException {
        IOException gone = new IOException("Broken pipe");
        doThrow(gone).when(emitter).send(CHANGE, MediaType.APPLICATION_JSON);

        assertDoesNotThrow(() -> observer.update(CHANGE));
        verify(emitter).completeWithError(gone);
    }

    @Test
    void anAlreadyCompletedEmitterIsHandledTheSameWay() throws IOException {
        IllegalStateException completed = new IllegalStateException("already completed");
        doThrow(completed).when(emitter).send(CHANGE, MediaType.APPLICATION_JSON);

        assertDoesNotThrow(() -> observer.update(CHANGE));
        verify(emitter).completeWithError(completed);
    }
}
