package com.shotboard.commands;

import com.shotboard.models.Shot;

/**
 * Command pattern - ConcreteCommand participant: deletes a shot and its frame file.
 */
public class DeleteShotCommand implements Command<Void> {

    private final CommandContext context;
    private final Long id;

    public DeleteShotCommand(CommandContext context, Long id) {
        this.context = context;
        this.id = id;
    }

    @Override
    public Void execute() {
        Shot shot = context.requireShot(id);
        String frame = shot.getFrameImage();
        // keep the scene's shot list in sync, so the cascade does not re-save the deleted shot
        shot.getScene().removeShot(shot);
        context.getShotsRepository().deleteById(id);
        // the file is removed only after the database delete succeeded
        context.getFrameStorage().delete(frame);
        return null;
    }
}
