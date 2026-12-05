package com.shotboard.commands;

import com.shotboard.models.Scene;
import com.shotboard.models.Shot;

import java.util.List;
import java.util.Objects;

/**
 * Command pattern - ConcreteCommand participant: deletes a scene together with its shots and their frame files.
 */
public class DeleteSceneCommand implements Command<Void> {

    private final CommandContext context;
    private final Long id;

    public DeleteSceneCommand(CommandContext context, Long id) {
        this.context = context;
        this.id = id;
    }

    @Override
    public Void execute() {
        Scene scene = context.requireScene(id);
        List<String> frames = scene.getShots().stream().map(Shot::getFrameImage).filter(Objects::nonNull).toList();
        // keep the movie's scene list in sync, so the cascade does not re-save the deleted scene
        scene.getMovie().removeScene(scene);
        context.getScenesRepository().deleteById(id); // cascades to the shots of the scene
        frames.forEach(context.getFrameStorage()::delete);
        return null;
    }
}
