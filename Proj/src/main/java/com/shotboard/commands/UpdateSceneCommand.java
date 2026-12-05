package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.models.Scene;

/**
 * Command pattern - ConcreteCommand participant: updates the fields (and optionally the number) of a scene.
 */
public class UpdateSceneCommand implements Command<Scene> {

    private final CommandContext context;
    private final Long id;
    private final Scene sceneData;

    public UpdateSceneCommand(CommandContext context, Long id, Scene sceneData) {
        this.context = context;
        this.id = id;
        this.sceneData = sceneData;
    }

    @Override
    public Scene execute() {
        Scene scene = context.requireScene(id);
        if (sceneData == null) {
            throw new BadRequestException("Scene data is required");
        }
        SceneFields.copy(sceneData, scene);
        // no number in the request -> the scene keeps its current number
        if (sceneData.getNumber() != null) {
            scene.setNumber(SceneFields.resolveNumber(context, scene.getMovie(), sceneData.getNumber(), scene));
        }
        return context.getScenesRepository().save(scene);
    }
}
