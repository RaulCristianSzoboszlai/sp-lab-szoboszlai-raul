package com.shotboard.controllers;

import com.shotboard.commands.*;
import com.shotboard.models.Scene;
import com.shotboard.observer.StoryboardChange;
import com.shotboard.observer.StoryboardChangeSubject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * REST API for the scenes of a movie. Every operation is delegated to a {@link Command}; every change is announced
 * to the {@link StoryboardChangeSubject}.
 * <p>
 * Command pattern - Client / Invoker participant: builds the concrete commands and executes them.
 * Observer pattern - notifies the ConcreteSubject after every successful change.
 */
@RestController
@RequestMapping("/api")
public class ScenesController {

    private final CommandContext commandContext;
    private final StoryboardChangeSubject changes;

    /**
     * @param subject notified after every successful change, so the browsers showing the movie refresh (Observer)
     */
    public ScenesController(CommandContext commandContext, StoryboardChangeSubject subject) {
        this.commandContext = commandContext;
        this.changes = subject;
    }

    @GetMapping("/movies/{movieId}/scenes")
    public ResponseEntity<List<Scene>> getScenesOfMovie(@PathVariable Long movieId) {
        return ResponseEntity.ok(new GetScenesOfMovieCommand(commandContext, movieId).execute());
    }

    @PostMapping("/movies/{movieId}/scenes")
    public ResponseEntity<Scene> createScene(@PathVariable Long movieId, @RequestBody Scene scene) {
        Scene saved = new CreateSceneCommand(commandContext, movieId, scene).execute();
        changes.changed(movieId, StoryboardChange.SCENE, StoryboardChange.CREATED, saved.getId());
        return ResponseEntity.created(URI.create("/api/scenes/" + saved.getId())).body(saved);
    }

    @GetMapping("/scenes/{id}")
    public ResponseEntity<Scene> getSceneById(@PathVariable Long id) {
        return ResponseEntity.ok(new GetSceneByIdCommand(commandContext, id).execute());
    }

    @PutMapping("/scenes/{id}")
    public ResponseEntity<Scene> updateScene(@PathVariable Long id, @RequestBody Scene scene) {
        Scene updated = new UpdateSceneCommand(commandContext, id, scene).execute();
        changes.changed(updated.getMovieId(), StoryboardChange.SCENE, StoryboardChange.UPDATED, id);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/scenes/{id}")
    public ResponseEntity<Void> deleteScene(@PathVariable Long id) {
        Long movieId = new GetSceneByIdCommand(commandContext, id).execute().getMovieId(); // 404 if unknown
        new DeleteSceneCommand(commandContext, id).execute();
        changes.changed(movieId, StoryboardChange.SCENE, StoryboardChange.DELETED, id);
        return ResponseEntity.noContent().build();
    }
}
