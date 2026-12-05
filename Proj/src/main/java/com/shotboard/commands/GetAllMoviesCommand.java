package com.shotboard.commands;

import com.shotboard.models.Movie;

import java.util.List;

/**
 * Command pattern - ConcreteCommand participant: returns all the movies.
 */
public class GetAllMoviesCommand implements Command<List<Movie>> {

    private final CommandContext context;

    public GetAllMoviesCommand(CommandContext context) {
        this.context = context;
    }

    @Override
    public List<Movie> execute() {
        return context.getMoviesRepository().findAll();
    }
}
