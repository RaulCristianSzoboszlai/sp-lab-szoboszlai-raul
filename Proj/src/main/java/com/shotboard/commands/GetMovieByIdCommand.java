package com.shotboard.commands;

import com.shotboard.models.Movie;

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
