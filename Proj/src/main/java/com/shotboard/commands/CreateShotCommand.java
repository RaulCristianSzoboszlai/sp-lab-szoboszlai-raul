package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.models.Scene;
import com.shotboard.models.Shot;

/**
 * Command pattern - ConcreteCommand participant: adds a shot to a scene; without a number it gets the next free one.
 */
public class CreateShotCommand implements Command<Shot> {

    private final CommandContext context;
    private final Long sceneId;
    private final Shot shotData;

    public CreateShotCommand(CommandContext context, Long sceneId, Shot shotData) {
        this.context = context;
        this.sceneId = sceneId;
        this.shotData = shotData;
    }

    @Override
    public Shot execute() {
        Scene scene = context.requireScene(sceneId);
        if (shotData == null) {
            throw new BadRequestException("Shot data is required");
        }
        Shot shot = new Shot();
        ShotFields.copy(shotData, shot);
        shot.setNumber(ShotFields.resolveNumber(context, scene, shotData.getNumber(), null));
        scene.addShot(shot);
        return context.getShotsRepository().save(shot);
    }
}
