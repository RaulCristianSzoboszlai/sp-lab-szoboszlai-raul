package com.shotboard.controllers;

import com.shotboard.commands.*;
import com.shotboard.models.Movie;
import com.shotboard.persistence.CrudRepository;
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

    public MoviesController(CrudRepository<Movie, Long> moviesRepository) {
        this.commandContext = new CommandContext(moviesRepository);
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

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMovie(@PathVariable Long id) {
        new DeleteMovieCommand(commandContext, id).execute();
        return ResponseEntity.noContent().build();
    }
}
