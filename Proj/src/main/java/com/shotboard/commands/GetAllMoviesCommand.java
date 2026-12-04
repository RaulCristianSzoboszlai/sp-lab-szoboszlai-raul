package com.shotboard.commands;

import com.shotboard.models.Movie;

import java.util.List;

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
