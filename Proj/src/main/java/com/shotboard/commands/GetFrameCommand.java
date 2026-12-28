package com.shotboard.commands;

import com.shotboard.controllers.NotFoundException;
import com.shotboard.models.Shot;
import com.shotboard.storage.FrameImage;
import com.shotboard.storage.FrameImageProxy;

/**
 * Command pattern - ConcreteCommand participant: returns the storyboard frame of a shot.
 * The result is a lazy {@link FrameImageProxy} (Proxy pattern): the bytes are read from GridFS
 * only if the caller asks for the content.
 */
public class GetFrameCommand implements Command<FrameImage> {

    private final CommandContext context;
    private final Long shotId;

    public GetFrameCommand(CommandContext context, Long shotId) {
        this.context = context;
        this.shotId = shotId;
    }

    @Override
    public FrameImage execute() {
        Shot shot = context.requireShot(shotId);
        if (shot.getFrameImage() == null) {
            throw new NotFoundException("Shot with id " + shotId + " has no storyboard frame");
        }
        FrameImageProxy frame = context.getFrameStorage().load(shot.getFrameImage());
        if (!frame.exists()) {
            throw new NotFoundException("The storyboard frame of shot " + shotId + " is missing from the storage");
        }
        return frame;
    }
}
