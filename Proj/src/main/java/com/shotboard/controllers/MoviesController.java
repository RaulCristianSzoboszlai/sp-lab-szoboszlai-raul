package com.shotboard.controllers;

import com.shotboard.commands.*;
import com.shotboard.dto.MovieSummary;
import com.shotboard.dto.TreeNode;
import com.shotboard.models.Movie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * REST API for movies. Every operation is delegated to a {@link Command}.
 */
@RestController
@RequestMapping("/api/movies")
public class MoviesController {

    private final CommandContext commandContext;

    public MoviesController(CommandContext commandContext) {
        this.commandContext = commandContext;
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
        return ResponseEntity.created(URI.create("/api/movies/" + saved.getId())).body(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Movie> updateMovie(@PathVariable Long id, @RequestBody Movie movie) {
        return ResponseEntity.ok(new UpdateMovieCommand(commandContext, id, movie).execute());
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
        return ResponseEntity.noContent().build();
    }
}
