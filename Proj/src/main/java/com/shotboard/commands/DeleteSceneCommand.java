package com.shotboard.commands;

import com.shotboard.models.Scene;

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
        // keep the movie's scene list in sync, so the cascade does not re-save the deleted scene
        scene.getMovie().removeScene(scene);
        context.getScenesRepository().deleteById(id);
        return null;
    }
}
