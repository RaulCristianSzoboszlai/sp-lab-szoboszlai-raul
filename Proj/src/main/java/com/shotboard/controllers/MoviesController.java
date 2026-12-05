package com.shotboard.controllers;

import com.shotboard.commands.*;
import com.shotboard.dto.MovieSummary;
import com.shotboard.dto.TreeNode;
import com.shotboard.models.Movie;
import com.shotboard.observer.StoryboardChange;
import com.shotboard.observer.StoryboardChangeSubject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * REST API for movies. Every operation is delegated to a {@link Command}; every change is announced
 * to the {@link StoryboardChangeSubject}.
 * <p>
 * Command pattern - Client / Invoker participant: builds the concrete commands and executes them.
 * Observer pattern - notifies the ConcreteSubject after every successful change.
 */
@RestController
@RequestMapping("/api/movies")
public class MoviesController {

    private final CommandContext commandContext;
    private final StoryboardChangeSubject changes;

    /**
     * @param subject notified after every successful change, so the browsers showing the movie refresh (Observer)
     */
    public MoviesController(CommandContext commandContext, StoryboardChangeSubject subject) {
        this.commandContext = commandContext;
        this.changes = subject;
    }

    @GetMapping
    public ResponseEntity<List<Movie>> getAllMovies() {
        return ResponseEntity.ok(new GetAllMoviesCommand(commandContext).execute());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Movie> getMovieById(@PathVariable Long id) {
        return ResponseEntity.ok(new GetMovieByIdCommand(commandContext, id).execute());
    }

    @PostMapping
    public ResponseEntity<Movie> createMovie(@RequestBody Movie movie) {
        Movie saved = new CreateMovieCommand(commandContext, movie).execute();
        changes.changed(saved.getId(), StoryboardChange.MOVIE, StoryboardChange.CREATED, saved.getId());
        return ResponseEntity.created(URI.create("/api/movies/" + saved.getId())).body(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Movie> updateMovie(@PathVariable Long id, @RequestBody Movie movie) {
        Movie updated = new UpdateMovieCommand(commandContext, id, movie).execute();
        changes.changed(id, StoryboardChange.MOVIE, StoryboardChange.UPDATED, id);
        return ResponseEntity.ok(updated);
    }

    /**
     * The whole Movie -> Scene -> Shot tree of the movie (the flat endpoints never nest children).
     */
    @GetMapping("/{id}/tree")
    public ResponseEntity<TreeNode> getMovieTree(@PathVariable Long id) {
        return ResponseEntity.ok(new GetMovieTreeCommand(commandContext, id).execute());
    }

    /**
     * Production summary: runtime, shots per scene, longest scene, shots grouped by location / camera angle / time of day.
     */
    @GetMapping("/{id}/summary")
    public ResponseEntity<MovieSummary> getMovieSummary(@PathVariable Long id) {
        return ResponseEntity.ok(new GetMovieSummaryCommand(commandContext, id).execute());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMovie(@PathVariable Long id) {
        new DeleteMovieCommand(commandContext, id).execute();
        changes.changed(id, StoryboardChange.MOVIE, StoryboardChange.DELETED, id);
        return ResponseEntity.noContent().build();
    }
}
