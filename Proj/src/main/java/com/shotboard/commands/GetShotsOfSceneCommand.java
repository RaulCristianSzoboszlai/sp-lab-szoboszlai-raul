package com.shotboard.commands;

import com.shotboard.models.Shot;

import java.util.List;

/**
 * Command pattern - ConcreteCommand participant: returns the shots of a scene, ordered by number.
 */
public class GetShotsOfSceneCommand implements Command<List<Shot>> {

    private final CommandContext context;
    private final Long sceneId;

    public GetShotsOfSceneCommand(CommandContext context, Long sceneId) {
        this.context = context;
        this.sceneId = sceneId;
    }

    @Override
    public List<Shot> execute() {
        context.requireScene(sceneId); // 404 for an unknown scene instead of an empty list
        return context.getShotsRepository().findAllByParentId(sceneId);
    }
}
