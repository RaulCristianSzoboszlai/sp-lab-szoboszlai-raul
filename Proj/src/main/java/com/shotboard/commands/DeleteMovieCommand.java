package com.shotboard.commands;

import com.shotboard.models.Movie;
import com.shotboard.models.Shot;

import java.util.List;
import java.util.Objects;

/**
 * Command pattern - ConcreteCommand participant: deletes a movie together with its scenes, shots and their frame files.
 */
public class DeleteMovieCommand implements Command<Void> {

    private final CommandContext context;
    private final Long id;

    public DeleteMovieCommand(CommandContext context, Long id) {
        this.context = context;
        this.id = id;
    }

    @Override
    public Void execute() {
        Movie movie = context.requireMovie(id);
        List<String> frames = movie.getScenes().stream()
                .flatMap(scene -> scene.getShots().stream())
                .map(Shot::getFrameImage)
                .filter(Objects::nonNull)
                .toList();
        context.getMoviesRepository().deleteById(id); // cascades to the scenes and their shots
        frames.forEach(context.getFrameStorage()::delete);
        return null;
    }
}
