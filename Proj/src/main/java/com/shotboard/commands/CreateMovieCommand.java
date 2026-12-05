package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.models.Movie;

/**
 * Command pattern - ConcreteCommand participant: creates a movie after validating its fields.
 */
public class CreateMovieCommand implements Command<Movie> {

    private final CommandContext context;
    private final Movie movieData;

    public CreateMovieCommand(CommandContext context, Movie movieData) {
        this.context = context;
        this.movieData = movieData;
    }

    @Override
    public Movie execute() {
        if (movieData == null) {
            throw new BadRequestException("Movie data is required");
        }
        Movie movie = new Movie();
        MovieFields.copy(movieData, movie);
        return context.getMoviesRepository().save(movie);
    }
}
