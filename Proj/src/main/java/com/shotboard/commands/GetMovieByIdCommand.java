package com.shotboard.commands;

import com.shotboard.models.Movie;

/**
 * Command pattern - ConcreteCommand participant: returns one movie (404 if it does not exist).
 */
public class GetMovieByIdCommand implements Command<Movie> {

    private final CommandContext context;
    private final Long id;

    public GetMovieByIdCommand(CommandContext context, Long id) {
        this.context = context;
        this.id = id;
    }

    @Override
    public Movie execute() {
        return context.requireMovie(id);
    }
}
