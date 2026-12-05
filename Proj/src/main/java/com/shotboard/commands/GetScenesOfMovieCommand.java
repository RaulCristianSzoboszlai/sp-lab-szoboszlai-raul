package com.shotboard.commands;

import com.shotboard.models.Scene;

import java.util.List;

/**
 * Command pattern - ConcreteCommand participant: returns the scenes of a movie, ordered by number.
 */
public class GetScenesOfMovieCommand implements Command<List<Scene>> {

    private final CommandContext context;
    private final Long movieId;

    public GetScenesOfMovieCommand(CommandContext context, Long movieId) {
        this.context = context;
        this.movieId = movieId;
    }

    @Override
    public List<Scene> execute() {
        context.requireMovie(movieId); // 404 for an unknown movie instead of an empty list
        return context.getScenesRepository().findAllByParentId(movieId);
    }
}
