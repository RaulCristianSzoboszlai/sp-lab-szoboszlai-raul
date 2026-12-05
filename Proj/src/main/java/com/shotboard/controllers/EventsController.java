package com.shotboard.controllers;

import com.shotboard.observer.SseObserver;
import com.shotboard.observer.StoryboardChangeSubject;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Opens a server-sent events stream ({@code new EventSource("/api/events")} in the UI); every browser gets
 * its own {@link SseObserver} attached to the {@link StoryboardChangeSubject}, so it is pushed every change
 * of the storyboard and can refresh the movie it is showing (live updates between tabs).
 */
@RestController
public class EventsController {

    private final StoryboardChangeSubject subject;
    // open streams, closed on shutdown so the server does not wait for never-ending SSE requests
    private final Set<SseEmitter> openEmitters = ConcurrentHashMap.newKeySet();

    public EventsController(StoryboardChangeSubject subject) {
        this.subject = subject;
    }

    @GetMapping(value = "/api/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events() {
        final SseEmitter emitter = new SseEmitter(0L); // no timeout
        final SseObserver observer = new SseObserver(emitter);
        subject.attach(observer);
        openEmitters.add(emitter);
        // stop notifying clients that disconnected
        emitter.onCompletion(() -> close(emitter, observer));
        emitter.onTimeout(() -> close(emitter, observer));
        emitter.onError(e -> close(emitter, observer));
        try {
            // a comment line flushes the response headers at once, so the browser knows it is connected
            emitter.send(SseEmitter.event().comment("connected"));
        } catch (IOException e) {
            emitter.completeWithError(e);
        }
        return emitter;
    }

    private void close(SseEmitter emitter, SseObserver observer) {
        subject.detach(observer);
        openEmitters.remove(emitter);
    }

    @EventListener(ContextClosedEvent.class)
    public void completeOpenEmitters() {
        openEmitters.forEach(SseEmitter::complete);
        openEmitters.clear();
    }
}
