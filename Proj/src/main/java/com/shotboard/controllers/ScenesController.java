package com.shotboard.controllers;

import com.shotboard.commands.*;
import com.shotboard.models.Scene;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * REST API for the scenes of a movie. Every operation is delegated to a {@link Command}.
 */
@RestController
@RequestMapping("/api")
public class ScenesController {

    private final CommandContext commandContext;

    public ScenesController(CommandContext commandContext) {
        this.commandContext = commandContext;
    }

    @GetMapping("/movies/{movieId}/scenes")
    public ResponseEntity<List<Scene>> getScenesOfMovie(@PathVariable Long movieId) {
        return ResponseEntity.ok(new GetScenesOfMovieCommand(commandContext, movieId).execute());
    }

    @PostMapping("/movies/{movieId}/scenes")
    public ResponseEntity<Scene> createScene(@PathVariable Long movieId, @RequestBody Scene scene) {
        Scene saved = new CreateSceneCommand(commandContext, movieId, scene).execute();
        return ResponseEntity.created(URI.create("/api/scenes/" + saved.getId())).body(saved);
    }

    @GetMapping("/scenes/{id}")
    public ResponseEntity<Scene> getSceneById(@PathVariable Long id) {
        return ResponseEntity.ok(new GetSceneByIdCommand(commandContext, id).execute());
    }

    @PutMapping("/scenes/{id}")
    public ResponseEntity<Scene> updateScene(@PathVariable Long id, @RequestBody Scene scene) {
        return ResponseEntity.ok(new UpdateSceneCommand(commandContext, id, scene).execute());
    }

    @DeleteMapping("/scenes/{id}")
    public ResponseEntity<Void> deleteScene(@PathVariable Long id) {
        new DeleteSceneCommand(commandContext, id).execute();
        return ResponseEntity.noContent().build();
    }
}
