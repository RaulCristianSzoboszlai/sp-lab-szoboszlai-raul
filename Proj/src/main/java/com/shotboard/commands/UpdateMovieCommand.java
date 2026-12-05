package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.models.Movie;

/**
 * Command pattern - ConcreteCommand participant: updates the fields of a movie.
 */
public class UpdateMovieCommand implements Command<Movie> {

    private final CommandContext context;
    private final Long id;
    private final Movie movieData;

    public UpdateMovieCommand(CommandContext context, Long id, Movie movieData) {
        this.context = context;
        this.id = id;
        this.movieData = movieData;
    }

    @Override
    public Movie execute() {
        Movie movie = context.requireMovie(id);
        if (movieData == null) {
            throw new BadRequestException("Movie data is required");
        }
        MovieFields.copy(movieData, movie);
        return context.getMoviesRepository().save(movie);
    }
}
