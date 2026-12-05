package com.shotboard.commands;

import com.shotboard.controllers.BadRequestException;
import com.shotboard.models.Shot;

/**
 * Command pattern - ConcreteCommand participant: updates the fields (and optionally the number) of a shot.
 */
public class UpdateShotCommand implements Command<Shot> {

    private final CommandContext context;
    private final Long id;
    private final Shot shotData;

    public UpdateShotCommand(CommandContext context, Long id, Shot shotData) {
        this.context = context;
        this.id = id;
        this.shotData = shotData;
    }

    @Override
    public Shot execute() {
        Shot shot = context.requireShot(id);
        if (shotData == null) {
            throw new BadRequestException("Shot data is required");
        }
        ShotFields.copy(shotData, shot);
        // no number in the request -> the shot keeps its current number
        if (shotData.getNumber() != null) {
            shot.setNumber(ShotFields.resolveNumber(context, shot.getScene(), shotData.getNumber(), shot));
        }
        return context.getShotsRepository().save(shot);
    }
}
