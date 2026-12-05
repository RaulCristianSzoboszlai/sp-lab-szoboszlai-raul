package com.shotboard.commands;

import com.shotboard.controllers.NotFoundException;
import com.shotboard.models.Shot;

/**
 * Command pattern - ConcreteCommand participant: removes the storyboard frame of a shot (the shot itself is kept).
 */
public class DeleteFrameCommand implements Command<Shot> {

    private final CommandContext context;
    private final Long shotId;

    public DeleteFrameCommand(CommandContext context, Long shotId) {
        this.context = context;
        this.shotId = shotId;
    }

    @Override
    public Shot execute() {
        Shot shot = context.requireShot(shotId);
        String frame = shot.getFrameImage();
        if (frame == null) {
            throw new NotFoundException("Shot with id " + shotId + " has no storyboard frame");
        }
        shot.setFrameImage(null);
        Shot saved = context.getShotsRepository().save(shot);
        context.getFrameStorage().delete(frame);
        return saved;
    }
}
