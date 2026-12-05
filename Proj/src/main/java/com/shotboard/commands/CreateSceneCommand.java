package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.models.Movie;
import com.shotboard.models.Scene;

/**
 * Command pattern - ConcreteCommand participant: adds a scene to a movie; without a number it gets the next free one.
 */
public class CreateSceneCommand implements Command<Scene> {

    private final CommandContext context;
    private final Long movieId;
    private final Scene sceneData;

    public CreateSceneCommand(CommandContext context, Long movieId, Scene sceneData) {
        this.context = context;
        this.movieId = movieId;
        this.sceneData = sceneData;
    }

    @Override
    public Scene execute() {
        Movie movie = context.requireMovie(movieId);
        if (sceneData == null) {
            throw new BadRequestException("Scene data is required");
        }
        Scene scene = new Scene();
        SceneFields.copy(sceneData, scene);
        scene.setNumber(SceneFields.resolveNumber(context, movie, sceneData.getNumber(), null));
        movie.addScene(scene);
        return context.getScenesRepository().save(scene);
    }
}
