package com.shotboard.observer;

import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

/**
 * Observer pattern - ConcreteObserver participant: pushes every storyboard change, as a JSON
 * server-sent event, to the browser listening on the wrapped {@link SseEmitter}.
 */
public class SseObserver implements Observer {

    private final SseEmitter emitter;

    public SseObserver(SseEmitter emitter) {
        this.emitter = emitter;
    }

    @Override
    public void update(StoryboardChange change) {
        try {
            emitter.send(change, MediaType.APPLICATION_JSON);
        } catch (IOException | IllegalStateException e) {
            // the client went away (or the emitter is already completed); end the stream,
            // the emitter's completion/error callbacks detach this observer from the subject
            emitter.completeWithError(e);
        }
    }
}
