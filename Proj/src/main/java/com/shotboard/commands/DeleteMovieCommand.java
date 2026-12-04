package com.shotboard.commands;

import com.shotboard.controllers.NotFoundException;

public class DeleteMovieCommand implements Command<Void> {

    private final CommandContext context;
    private final Long id;

    public DeleteMovieCommand(CommandContext context, Long id) {
        this.context = context;
        this.id = id;
    }

    @Override
    public Void execute() {
        if (!context.getMoviesRepository().existsById(id)) {
            throw NotFoundException.of("Movie", id);
        }
        context.getMoviesRepository().deleteById(id);
        return null;
    }
}
