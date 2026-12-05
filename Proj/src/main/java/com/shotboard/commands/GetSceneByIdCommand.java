package com.shotboard.commands;

import com.shotboard.models.Scene;

/**
 * Command pattern - ConcreteCommand participant: returns one scene (404 if it does not exist).
 */
public class GetSceneByIdCommand implements Command<Scene> {

    private final CommandContext context;
    private final Long id;

    public GetSceneByIdCommand(CommandContext context, Long id) {
        this.context = context;
        this.id = id;
    }

    @Override
    public Scene execute() {
        return context.requireScene(id);
    }
}
